import {test, expect} from '@playwright/test';
import {writeFile} from 'node:fs/promises';

for (const kind of ['normal', 'skip', 'pure']) {
  test('native hidden class commit signals: ' + kind, async ({page}, testInfo) => {
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    page.on('console', message => { if (message.type() === 'error') errors.push(message.text()); });
    await page.goto('/?fixture=hidden-commit-probe');
    await expect.poll(() => page.evaluate(() => typeof globalThis.hiddenClassCommitProbe)).toBe('function');
    const result = await page.evaluate(kind => globalThis.hiddenClassCommitProbe(kind), kind);
    const evidence = testInfo.outputPath('native-public-commit-signals.json');
    await writeFile(evidence, JSON.stringify(result, null, 2));
    await testInfo.attach('native-public-commit-signals', {path: evidence, contentType: 'application/json'});
    const steps = Object.fromEntries(result.steps.map(step => [step.name, step]));
    const kinds = step => step.events.map(event => event.kind);
    expect(steps['hidden-own']).toMatchObject({state: 1, attached: false, samePeer: true, sameNode: true, hidden: true});
    for (const name of ['hidden-own', 'hidden-empty', 'hidden-derived']) {
      expect(kinds(steps[name])).not.toContain('class:commit');
      expect(kinds(steps[name])).not.toContain('class:callback');
      expect(kinds(steps[name])).not.toContain('class:empty-callback');
      expect(kinds(steps[name])).not.toContain('profiler:inner');
      expect(kinds(steps[name])).not.toContain('child:layout');
      expect(kinds(steps[name])).toContain('profiler:outer');
    }
    expect(kinds(steps['hidden-own'])).not.toContain('owner:insertion');
    expect(kinds(steps['hidden-empty'])).not.toContain('owner:insertion');
    if (kind === 'skip') {
      expect(steps['hidden-own'].dom).toBe('0:0');
      expect(kinds(steps['hidden-own'])).not.toContain('child:insertion');
      expect(kinds(steps['hidden-empty'])).not.toContain('child:insertion');
    } else {
      expect(steps['hidden-own'].dom).toBe('1:0');
      expect(steps['hidden-own'].events).toContainEqual({kind: 'child:insertion', value: '1:0'});
      if (kind === 'pure') expect(kinds(steps['hidden-empty'])).not.toContain('child:insertion');
    }
    expect(steps.reveal).toMatchObject({state: 2, attached: true, samePeer: true, sameNode: true, hidden: false});
    // Record the actual pinned native runtime, including callbacks not delivered on bailout.
    expect(steps.reveal.events.filter(event => event.kind.endsWith('callback'))).toEqual(
      kind === 'skip' ? [] : kind === 'pure' ? [{kind: 'class:callback', value: 2}] :
        [{kind: 'class:callback', value: 2}, {kind: 'class:empty-callback', value: 2}]);
    if (kind !== 'skip') {
      expect(steps['suspended-derived']).toMatchObject({state: 99, dom: '2:0', samePeer: true, sameNode: true});
      expect(kinds(steps['suspended-derived'])).toContain('child:suspend');
      expect(kinds(steps['suspended-derived'])).not.toContain('owner:insertion');
      expect(steps['retained-descendant']).toMatchObject({state: 99, dom: '2:1', samePeer: true, sameNode: true});
      for (const id of ['inner', 'outer']) {
        expect(steps['retained-descendant'].events).toContainEqual({kind: 'profiler:' + id,
          value: {phase: 'update', sampledState: 99}});
      }
      expect(kinds(steps['retained-descendant'])).not.toContain('owner:insertion');
      expect(steps['retained-descendant'].events).toContainEqual({kind: 'child:insertion', value: '2:1'});
      expect(result.steps.flatMap(step => step.events)).not.toContainEqual({kind: 'class:commit', value: 99});
      expect(steps['release-abandoned'].dom).toBe('2:1');
      expect(steps['hide-again'].state).toBe(2);
    }
    expect(steps['delete-hidden']).toMatchObject({attached: false, dom: null});
    expect(kinds(steps['delete-hidden'])).toContain('owner:insertion-cleanup');
    expect(steps['show-deleted'].dom).toBeNull();
    expect(steps.remount).toMatchObject({state: 2, dom: '2:0', attached: true, samePeer: false, sameNode: false});
    expect(result.steps.flatMap(step => step.events).filter(event => event.kind === 'deleted:callback')).toEqual([]);
    expect(errors).toEqual([]);
  });
}
