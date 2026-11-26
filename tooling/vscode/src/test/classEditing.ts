import * as assert from 'node:assert/strict';
import * as vscode from 'vscode';
import { access, readFile } from 'node:fs/promises';

async function eventually<T>(read: () => PromiseLike<T>, accepts: (value:T) => boolean, message:string):Promise<T> {
  const deadline=Date.now()+90_000;
  let latest:T;
  do {
    latest=await read(); if(accepts(latest)) return latest;
    await new Promise(resolve=>setTimeout(resolve,200));
  } while(Date.now()<deadline);
  assert.fail(message+': '+JSON.stringify(latest));
}
const label=(item:vscode.CompletionItem)=>typeof item.label==='string'?item.label:item.label.label;
const target=(item:vscode.Location|vscode.LocationLink)=>'targetUri' in item?item.targetUri:item.uri;

/** Runs against the installed VSIX and the real imported Java project/JDT server. */
export async function verifyClassEditing(root:vscode.Uri):Promise<void> {
  const uri=vscode.Uri.joinPath(root,'apps/counter-app/src/main/jx/editor/classes/EditorClass.jx');
  const document=await vscode.workspace.openTextDocument(uri);
  await vscode.window.showTextDocument(document);
  const generated=vscode.Uri.joinPath(root,'apps/counter-app/target/generated-sources/jx/editor/classes/EditorClass.java');
  const generatedBefore=await readFile(generated.fsPath,'utf8');
  const at=(text:string,advance=0)=> {
    const offset=document.getText().indexOf(text); assert.ok(offset>=0,text);
    return document.positionAt(offset+advance);
  };
  const replace=async(text:string,replacement:string)=> {
    const start=at(text), edit=new vscode.WorkspaceEdit();
    edit.replace(uri,new vscode.Range(start,document.positionAt(document.offsetAt(start)+text.length)),replacement);
    assert.equal(await vscode.workspace.applyEdit(edit),true);
  };
  const complete=(text:string,advance:number)=>vscode.commands.executeCommand<vscode.CompletionList>(
    'vscode.executeCompletionItemProvider',uri,at(text,advance),undefined,50);

  await eventually(()=>complete('withCount(1)','withCo'.length),value=>!!value?.items.some(item=>label(item)==='withCount'
    && item.kind===vscode.CompletionItemKind.Method),'JDT completion uses the generated typed state builder');
  await eventually(()=>complete('previousState.count','previousState.co'.length),value=>!!value?.items.some(item=>label(item)==='count'
    && item.kind===vscode.CompletionItemKind.Method),'JDT resolves nullable lifecycle state record members');
  await eventually(()=>complete('theme.get','theme.ge'.length),value=>!!value?.items.some(item=>label(item)==='get'
    && item.kind===vscode.CompletionItemKind.Method),'JDT resolves constructor-injected context Supplier');
  const definitions=await vscode.commands.executeCommand<(vscode.Location|vscode.LocationLink)[]>(
    'vscode.executeDefinitionProvider',uri,at('props().label','props().'.length));
  assert.ok(definitions?.some(item=>target(item).toString()===uri.toString()),'Record accessor navigation returns authored .jx');
  const signatures=await vscode.commands.executeCommand<vscode.SignatureHelp>('vscode.executeSignatureHelpProvider',
    uri,at('withCount(1)','withCount('.length));
  assert.ok(signatures?.signatures.some(signature=>signature.label.includes('withCount')&&signature.label.includes('Integer')),
    'Generated Presence setter exposes its typed Java parameter');

  await replace('event -> change()','event -> event.');
  await eventually(()=>complete('event.','event.'.length),value=>!!value?.items.some(item=>label(item)==='preventDefault'),
    'Incomplete class event expression retains the native Event type');
  await replace('event -> event.','event -> change()');
  await replace('state().count().toString()','state().co');
  await eventually(()=>complete('state().co','state().co'.length),value=>!!value?.items.some(item=>label(item)==='count'),
    'Incomplete class child expression retains Model type');
  await replace('state().co','state().count().toString()');

  const heading='String heading = format(props().label());';
  await replace(heading,heading+'\n        ArrayList<String> names = new ArrayList<>();');
  const imports=await eventually(()=>complete('new ArrayList','new ArrayL'.length),value=>!!value?.items.some(item=>
    label(item).startsWith('ArrayList')&&item.additionalTextEdits?.some(edit=>edit.newText.includes('import java.util.ArrayList;'))),
    'Native class completion resolves an import edit');
  const imported=imports.items.find(item=>label(item).startsWith('ArrayList')&&item.additionalTextEdits?.some(edit=>edit.newText.includes('import java.util.ArrayList;')))!;
  const importEdit=new vscode.WorkspaceEdit(); importEdit.set(uri,imported.additionalTextEdits!);
  assert.equal(await vscode.workspace.applyEdit(importEdit),true);
  assert.ok(document.getText().includes('import java.util.ArrayList;'));

  await replace('withCount(1)','withCount("wrong-count")');
  const bad=at('"wrong-count"');
  await eventually(async()=>vscode.languages.getDiagnostics(uri),value=>value.some(diagnostic=>diagnostic.source==='Java'
    && diagnostic.severity===vscode.DiagnosticSeverity.Error&&diagnostic.range.start.line===bad.line),
    'Native JDT type diagnostic maps a class-builder error to authored source');
  await replace('withCount("wrong-count")','withCount(1)');
  await eventually(async()=>vscode.languages.getDiagnostics(uri),value=>!value.some(diagnostic=>diagnostic.source==='Java'
    && diagnostic.severity===vscode.DiagnosticSeverity.Error),'Fixing the class error clears native diagnostics');

  const callerUri=vscode.Uri.joinPath(root,'apps/counter-app/src/main/java/editor/classes/ClassUsage.java');
  const caller=await vscode.workspace.openTextDocument(callerUri);
  const references=await vscode.commands.executeCommand<vscode.Location[]>('vscode.executeReferenceProvider',uri,at('String format','String '.length));
  assert.ok(references?.some(location=>location.uri.toString()===callerUri.toString()),'Class method usages include ordinary Java');
  const rename=await vscode.commands.executeCommand<vscode.WorkspaceEdit>('vscode.executeDocumentRenameProvider',uri,at('String format','String '.length),'display');
  assert.ok(rename?.entries().some(([name])=>name.toString()===uri.toString()),'Class method declaration maps to authored source');
  assert.ok(rename.entries().some(([name])=>name.toString()===callerUri.toString()),'Java method caller is part of the native rename');
  assert.ok(rename.entries().every(([name])=>!name.path.includes('generated-sources')),'No generated Java edit escapes');
  assert.equal(await vscode.workspace.applyEdit(rename),true);
  assert.ok(document.getText().includes('String display(String value)'));
  assert.ok(document.getText().includes('display(props().label())'));
  assert.ok(caller.getText().includes('instance.display("Java caller")'));
  assert.ok(document.getText().includes('<section title={theme.get()}>'));

  await replace('<section title=', '<UnknownEditorTag title=');
  await replace('</section>', '</UnknownEditorTag>');
  const incompleteSource=document.getText(), callerBefore=caller.getText();
  let incompleteRename:vscode.WorkspaceEdit|undefined;
  try { incompleteRename=await vscode.commands.executeCommand<vscode.WorkspaceEdit>('vscode.executeDocumentRenameProvider',uri,
    at('class EditorClass','class '.length),'RenamedClass'); }
  catch(error) { assert.match(String(error),/complete|resolve|projection|rename/i); }
  assert.equal(incompleteRename,undefined,'Unresolved component tags return no structural edit');
  assert.equal(document.getText(),incompleteSource); assert.equal(caller.getText(),callerBefore);
  await access(uri.fsPath);
  await replace('<UnknownEditorTag title=', '<section title=');
  await replace('</UnknownEditorTag>', '</section>');

  const classRename=await vscode.commands.executeCommand<vscode.WorkspaceEdit>('vscode.executeDocumentRenameProvider',uri,
    at('class EditorClass','class '.length),'RenamedClass');
  assert.ok(classRename,'Native class rename returns a complete source edit');
  await access(uri.fsPath); // Computing a native edit must not itself move the source.
  assert.equal(await vscode.workspace.applyEdit(classRename),true);
  const renamedUri=vscode.Uri.joinPath(root,'apps/counter-app/src/main/jx/editor/classes/RenamedClass.jx');
  const renamed=await vscode.workspace.openTextDocument(renamedUri);
  assert.ok(renamed.getText().includes('extends ClassComponent<RenamedClass.Props, RenamedClass.Model, Void>'));
  assert.ok(renamed.getText().includes('public RenamedClass(Props props, Supplier<String> theme)'));
  assert.ok(caller.getText().includes('label(RenamedClass instance)'));
  const screen=await vscode.workspace.openTextDocument(vscode.Uri.joinPath(root,'apps/counter-app/src/main/jx/editor/classes/ClassScreen.jx'));
  assert.ok(screen.getText().includes('<RenamedClass label="EditorClass">EditorClass text</RenamedClass>'));
  await caller.save(); await renamed.save(); await screen.save();
  assert.equal(await readFile(generated.fsPath,'utf8'),generatedBefore,'Editor projection does not overwrite Maven output');
  assert.ok(!renamed.getText().includes('class StateUpdate'));
  console.log('PASS: installed class/context/derived/nullable native Java completion, navigation, imports, diagnostics, incomplete code, method and structural class rename.');
}
