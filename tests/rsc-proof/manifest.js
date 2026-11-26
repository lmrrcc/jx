// Build-owned Flight references for this proof. No request selects a module path.
export function validateManifest(manifest, modules) {
  if (manifest === null || typeof manifest !== 'object' || Array.isArray(manifest) ||
      modules.length !== 2 || Object.keys(manifest).length !== modules.length) {
    throw new Error('Invalid proof client manifest');
  }
  for (const module of modules) {
    const root = new URL('.', import.meta.url).href;
    if (typeof module !== 'string' || !module.startsWith(root)) throw new Error('Invalid proof module owner');
    const relative = decodeURIComponent(module.slice(root.length));
    if (!/^[a-zA-Z0-9_./-]+$/.test(relative) || relative.split('/').some(part => !part || part === '.' || part === '..')) throw new Error('Invalid proof module path');
    const entry = manifest[module];
    if (!Object.hasOwn(manifest, module) || entry === null || typeof entry !== 'object' ||
        entry.id !== './' + relative || entry.name !== '*' ||
        !Array.isArray(entry.chunks) || entry.chunks.length < 2 || entry.chunks.length > 16 || entry.chunks.length % 2) {
      throw new Error('Invalid proof client reference');
    }
    for (let index = 0; index < entry.chunks.length; index += 2) {
      if (typeof entry.chunks[index] !== 'string' || !/^[a-zA-Z0-9_-]{1,100}$/.test(entry.chunks[index]) ||
          typeof entry.chunks[index + 1] !== 'string' || !/^[a-zA-Z0-9_.-]{1,150}\.js$/.test(entry.chunks[index + 1])) {
        throw new Error('Invalid proof client chunk');
      }
    }
  }
  return manifest;
}
