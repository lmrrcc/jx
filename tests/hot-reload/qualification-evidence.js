const compilerPattern = /JX TeaVM stages: prepareMs=(\d+) dependencyMs=(\d+) compileMs=(\d+) mapMs=(\d+) commitMs=(\d+) heapUsedBytes=(\d+) heapMaxBytes=(\d+)/;
const timingPattern = /JX fast timing revision=([a-f0-9]+) javaMs=(\d+) teaVmMs=(\d+) bundleMs=(\d+) version=(\d+) scanMs=(\d+) quietMs=(\d+) publishMs=(\d+)/;

function requireEvidence(condition, detail) {
  if (!condition) throw new Error('Invalid hot qualification evidence: ' + detail);
}

function numbers(names, values) {
  const result = {};
  names.forEach((name, index) => {
    const value = Number(values[index]);
    requireEvidence(Number.isSafeInteger(value) && value >= 0, 'invalid ' + name);
    result[name] = value;
  });
  return result;
}

/** Retains every attempt; only an explicitly discarded revision can keep the old version. */
export function qualificationEvidence(log, initialVersion) {
  requireEvidence(Number.isSafeInteger(initialVersion) && initialVersion >= 0, 'invalid initial version');
  const attempts = [], compiler = [];
  let ready = false, pendingCompiler = null, discarded = null, version = initialVersion;
  for (const line of log.split('\n')) {
    if (line.includes('JX TeaVM stages:')) {
      const match = line.match(compilerPattern);
      requireEvidence(match && pendingCompiler === null, 'missing or duplicate compiler receipt');
      pendingCompiler = numbers(['prepareMs', 'dependencyMs', 'compileMs', 'mapMs', 'commitMs', 'heapUsedBytes', 'heapMaxBytes'], match.slice(1));
      compiler.push(pendingCompiler);
    } else if (line.includes('JX fast development ready:')) {
      requireEvidence(!ready && pendingCompiler !== null, 'missing or duplicate initial compilation');
      ready = true;
      pendingCompiler = null;
    } else if (line.includes('Discarded superseded JX build revision ')) {
      const match = line.match(/Discarded superseded JX build revision ([a-f0-9]{64})/);
      requireEvidence(ready && match && discarded === null, 'invalid superseded revision');
      discarded = match[1];
    } else if (line.includes('JX fast timing revision=')) {
      const match = line.match(timingPattern);
      requireEvidence(ready && match && match[1].length === 64, 'invalid timing receipt');
      const stage = {revision: match[1], ...numbers(['javaMs', 'teaVmMs', 'bundleMs', 'version', 'scanMs', 'quietMs', 'publishMs'], match.slice(2))};
      if (discarded !== null) {
        requireEvidence(stage.revision === discarded && stage.version === version && stage.publishMs === 0,
          'discarded attempt changed the published version or has a mismatched receipt');
      } else {
        requireEvidence(stage.version === version + 1 && pendingCompiler !== null,
          'published attempt did not advance exactly once with a compiler receipt');
        version = stage.version;
      }
      attempts.push({...stage, outcome: discarded === null ? 'published' : 'discarded', compiler: pendingCompiler});
      pendingCompiler = null;
      discarded = null;
    }
  }
  requireEvidence(ready && pendingCompiler === null && discarded === null, 'incomplete attempt receipts');
  return {attempts, stages: attempts.filter(attempt => attempt.outcome === 'published'), compiler};
}
