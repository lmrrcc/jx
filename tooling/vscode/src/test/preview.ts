import * as vscode from 'vscode';
import * as assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import * as path from 'node:path';

export async function verifyUnsavedPreview(extensionPath: string, root: vscode.Uri): Promise<void> {
  const module = path.join(root.fsPath, 'apps/preview-fixture');
  const source = path.join(module, 'src/main/jx/PreviewApp.jx');
  const original = 'public class PreviewApp { String value = "saved"; }\n';
  await mkdir(path.dirname(source), { recursive: true });
  await writeFile(path.join(module, 'pom.xml'), '<project/>');
  await writeFile(source, original);
  const fixture = process.env.JX_PREVIEW_FIXTURE;
  assert.ok(fixture, 'Native preview compiler fixture must be configured');
  const java = vscode.workspace.getConfiguration('jx').get<string>('javaPath', 'java');
  const process_ = spawn(java, ['-cp', path.join(extensionPath, 'server/jx-language-server.jar'), fixture, module],
    { stdio: ['ignore', 'ignore', 'pipe'] });
  let log = '';
  process_.stderr.on('data', chunk => { log = (log + chunk.toString()).slice(-8192); });
  const wait = async (check: () => Promise<boolean> | boolean, message: string) => {
    const end = Date.now() + 20_000;
    while (Date.now() < end) {
      if (process_.exitCode != null) assert.fail('Preview compiler exited: ' + log);
      if (await check()) return;
      await new Promise(resolve => setTimeout(resolve, 50));
    }
    assert.fail(message + '\n' + log);
  };
  try {
    await wait(async () => { try { await readFile(path.join(module, 'target/preview-fixture-ready')); return true; } catch { return false; } }, 'Preview fixture did not start');
    const uri = vscode.Uri.file(source);
    const document = await vscode.workspace.openTextDocument(uri);
    await vscode.window.showTextDocument(document);
    // The first compile is tiny; attachment is explicit and the fixture becomes ready
    // before its private descriptor is consumed by the command.
    await vscode.commands.executeCommand('jx.preview');
    const edit = new vscode.WorkspaceEdit();
    edit.replace(uri, new vscode.Range(document.positionAt(0), document.positionAt(document.getText().length)),
      'public class PreviewApp { String value = 123; }\n');
    assert.equal(await vscode.workspace.applyEdit(edit), true);
    await wait(() => vscode.languages.getDiagnostics(uri).some(d => d.source === 'JX preview' && d.severity === vscode.DiagnosticSeverity.Error),
      'The installed extension must publish compiler diagnostics from its unsaved preview');
    assert.equal(await readFile(source, 'utf8'), original);
    const repair = new vscode.WorkspaceEdit();
    repair.replace(uri, new vscode.Range(document.positionAt(0), document.positionAt(document.getText().length)), original.replace('saved', 'unsaved'));
    assert.equal(await vscode.workspace.applyEdit(repair), true);
    await wait(() => !vscode.languages.getDiagnostics(uri).some(d => d.source === 'JX preview'), 'New typing must clear old preview diagnostics');
    await vscode.commands.executeCommand('jx.stopPreview');
    assert.equal(await readFile(source, 'utf8'), original, 'Stopping preview must not save');
    assert.equal(document.isDirty, true);
    await vscode.commands.executeCommand('workbench.action.revertAndCloseActiveEditor');
  } finally {
    await vscode.commands.executeCommand('jx.stopPreview');
    if (process_.exitCode == null) {
      const closed = once(process_, 'exit');
      process_.kill('SIGTERM');
      const timeout = setTimeout(() => process_.kill('SIGKILL'), 5000);
      try { await closed; } finally { clearTimeout(timeout); }
    }
  }
}
