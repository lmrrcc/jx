import * as vscode from 'vscode';
import * as path from 'node:path';
import { LanguageClient } from 'vscode-languageclient/node';

type Action = 'CLAIM' | 'REPLACE' | 'STATUS' | 'RELEASE';
interface Buffer { path: string; version: number; text: string }
interface Result {
  acceptedRevision: number; completedRevision: number; sourceRevision: string;
  phase: 'STARTING' | 'READY' | 'BUILDING' | 'FAILED' | 'PAUSED';
  problems: { path: string; start: number; end: number; severity: 'ERROR' | 'WARNING'; code: string; message: string }[];
  message: string;
}
interface Submitted { document: vscode.TextDocument; version: number }
interface Attachment {
  module: string; client: LanguageClient; revision: number; dirty: boolean;
  submitted: Map<string, Submitted>;
}

/** Explicit opt-in only. Changes are coalesced while one request is active.
 * The Java language-server adapter owns credentials and the bounded HTTP client. */
export class UnsavedPreview implements vscode.Disposable {
  private attachment?: Attachment;
  private busy = false;
  private closed = false;
  private epoch = 0;
  private readonly diagnostics = vscode.languages.createDiagnosticCollection('jx-preview');
  private readonly status = vscode.window.createStatusBarItem(vscode.StatusBarAlignment.Left, 20);
  private readonly subscriptions: vscode.Disposable[];
  private readonly timer: NodeJS.Timeout;
  constructor(private readonly client: () => LanguageClient | undefined, private readonly log: vscode.LogOutputChannel) {
    const changed = () => {
      if (this.attachment) { this.attachment.dirty = true; this.diagnostics.clear(); }
    };
    this.subscriptions = [
      vscode.workspace.onDidChangeTextDocument(changed), vscode.workspace.onDidSaveTextDocument(changed),
      vscode.workspace.onDidOpenTextDocument(changed), vscode.workspace.onDidCloseTextDocument(changed)
    ];
    this.status.command = 'jx.stopPreview';
    this.status.tooltip = 'Unsaved JX preview is active. Click to restore saved sources.';
    this.timer = setInterval(() => { void this.drive(); }, 100);
  }
  async start(): Promise<void> {
    if (!vscode.workspace.isTrusted) throw new Error('Trust this workspace before previewing application code.');
    if (this.closed || this.attachment || this.busy) return;
    const document = vscode.window.activeTextEditor?.document;
    if (!document || document.uri.scheme !== 'file' || !vscode.workspace.getWorkspaceFolder(document.uri))
      throw new Error('Open a source file in the running frontend module.');
    const client = this.client();
    if (!client?.isRunning()) throw new Error('Start the JX language server before previewing unsaved sources.');
    const discovered = await client.sendRequest<{ moduleUri: string }>('jx/devProject', { sourceUri: document.uri.toString() });
    const module = vscode.Uri.parse(discovered.moduleUri).fsPath;
    const attachment: Attachment = { module, client, revision: 0, dirty: true, submitted: new Map() };
    const epoch = ++this.epoch;
    this.busy = true;
    try {
      await this.request(attachment, 'CLAIM');
      if (this.closed || epoch !== this.epoch) { await this.request(attachment, 'RELEASE'); return; }
      this.attachment = attachment; this.status.text = 'JX Preview: starting'; this.status.show();
    } finally { this.busy = false; }
    await this.drive();
  }
  async stop(): Promise<void> {
    ++this.epoch;
    const attachment = this.attachment; this.attachment = undefined;
    this.diagnostics.clear(); this.status.hide();
    if (attachment?.client.isRunning()) await this.request(attachment, 'RELEASE');
  }
  private request(attachment: Attachment, action: Action, buffers: Buffer[] = []): Promise<Result> {
    return attachment.client.sendRequest<Result>('jx/devPreview', {
      moduleUri: vscode.Uri.file(attachment.module).toString(), action, buffers
    });
  }
  private relative(attachment: Attachment, document: vscode.TextDocument): string | undefined {
    if (document.uri.scheme !== 'file') return;
    const relative = path.relative(attachment.module, document.uri.fsPath).split(path.sep).join('/');
    if (/^(src\/main\/jx\/.+\.jx|src\/main\/java\/.+\.java|src\/main\/web\/.+\.css)$/.test(relative)
      && !relative.split('/').some(part => part === '..' || part === '.')) return relative;
    return;
  }
  private nextStatus = 0;
  private async drive(): Promise<void> {
    const attachment = this.attachment;
    if (!attachment || this.busy || this.closed) return;
    if (!attachment.dirty && Date.now() < this.nextStatus) return;
    this.busy = true;
    try {
      if (this.client() !== attachment.client || !attachment.client.isRunning())
        throw new Error('Language server changed; start unsaved preview again.');
      let result: Result;
      if (attachment.dirty) {
        attachment.dirty = false; this.diagnostics.clear();
        const buffers: Buffer[] = [];
        const submitted = new Map<string, Submitted>();
        for (const document of vscode.workspace.textDocuments) {
          const relative = this.relative(attachment, document);
          if (relative === undefined) continue;
          submitted.set(relative, { document, version: document.version });
          if (document.isDirty) buffers.push({ path: relative, version: document.version, text: document.getText() });
        }
        attachment.submitted = submitted;
        result = await this.request(attachment, 'REPLACE', buffers);
        attachment.revision = result.acceptedRevision;
      } else result = await this.request(attachment, 'STATUS');
      this.nextStatus = Date.now() + 400;
      if (this.attachment !== attachment || attachment.dirty) return;
      this.status.text = 'JX Preview: ' + result.phase.toLowerCase();
      if (result.completedRevision !== attachment.revision || result.acceptedRevision !== attachment.revision) return;
      for (const submitted of attachment.submitted.values())
        if (submitted.document.isClosed || submitted.document.version !== submitted.version) return;
      const grouped = new Map<vscode.Uri, vscode.Diagnostic[]>();
      for (const problem of result.problems) {
        const submitted = attachment.submitted.get(problem.path);
        if (!submitted) continue;
        const document = submitted.document;
        if (problem.start < 0 || problem.end < problem.start || problem.end > document.getText().length) continue;
        const diagnostic = new vscode.Diagnostic(new vscode.Range(document.positionAt(problem.start), document.positionAt(problem.end)),
          problem.message, problem.severity === 'ERROR' ? vscode.DiagnosticSeverity.Error : vscode.DiagnosticSeverity.Warning);
        diagnostic.source = 'JX preview'; diagnostic.code = problem.code;
        const values = grouped.get(document.uri) ?? [];
        values.push(diagnostic); grouped.set(document.uri, values);
      }
      this.diagnostics.clear(); this.diagnostics.set([...grouped]);
      this.status.tooltip = result.message || 'Previewing unsaved sources. Click to restore saved sources.';
    } catch (failure) {
      if (this.attachment !== attachment) return;
      this.log.error('Unsaved preview stopped: ' + String(failure));
      await this.stop().catch(error => this.log.warn('Preview release failed: ' + String(error)));
      void vscode.window.showErrorMessage('JX unsaved preview stopped. ' + String(failure));
    } finally { this.busy = false; }
  }
  async shutdown(): Promise<void> { this.closed = true; clearInterval(this.timer); await this.stop(); }
  dispose(): void {
    this.closed = true; clearInterval(this.timer);
    void this.stop().catch(failure => this.log.warn('Preview release failed: ' + String(failure)));
    this.subscriptions.forEach(subscription => subscription.dispose());
    this.diagnostics.dispose(); this.status.dispose();
  }
}
