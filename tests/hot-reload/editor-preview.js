import { test, expect } from '@playwright/test';
import { readFile, writeFile, access } from 'node:fs/promises';
import path from 'node:path';

/** Real persistent compiler + React proof for the editor transport. IDE adapter
 * tests separately exercise their native documents, commands and diagnostics. */
export function qualifyEditorPreview({ development, port }) {
  test('unsaved editor batches compile Java and JX together, preserve state and never save application files', async ({ page }) => {
    await development('counter-app', port, async ({ project, url }) => {
      const sourcePath = 'src/main/jx/jx/example/counter/App.jx';
      const helperPath = 'src/main/java/jx/example/counter/PreviewLabels.java';
      const cssPath = 'src/main/web/style.css';
      const original = await readFile(path.join(project, sourcePath), 'utf8');
      const originalCss = await readFile(path.join(project, cssPath), 'utf8');
      const descriptor = JSON.parse(await readFile(path.join(project, 'target/jx/editor-session.json'), 'utf8'));
      let owner = '', revision = 0;
      const request = async (action, buffers = [], overrides = {}) => {
        const response = await fetch(descriptor.endpoint, { method: 'POST',
          headers: { Authorization: 'Bearer ' + descriptor.token, 'Content-Type': 'application/json' },
          body: JSON.stringify({ protocol: 1, action, owner, revision, buffers, ...overrides }),
          signal: AbortSignal.timeout(5000) });
        return { status: response.status, body: await response.json() };
      };
      const completed = async (phase = 'READY') => {
        let result;
        await expect.poll(async () => {
          result = await request('STATUS');
          expect(result.status).toBe(200);
          return result.body.completedRevision === revision ? result.body.phase : 'BUILDING';
        }, { timeout: 30_000, intervals: [50] }).toBe(phase);
        return result.body;
      };
      const replace = async buffers => {
        revision++;
        const result = await request('REPLACE', buffers);
        expect(result.status).toBe(200); expect(result.body.acceptedRevision).toBe(revision);
      };
      await page.goto(url);
      await page.getByRole('button', { name: 'Increment First counter', exact: true }).click();
      const count = page.getByRole('region', { name: 'First counter' }).getByRole('status');
      await expect(count).toHaveText('1');
      const claim = await request('CLAIM'); expect(claim.status).toBe(200); owner = claim.body.owner;
      expect((await request('CLAIM', [], { owner: '', revision: 0 })).status).toBe(409);
      const app = original.replace('Two counters. One Java application.</h1>', '{PreviewLabels.title()}</h1>');
      const helper = label => 'package jx.example.counter; public final class PreviewLabels { public static String title() { return "' + label + '"; } }';
      const buffers = (version, label, java = helper(label)) => [
        { path: sourcePath, version, text: app }, { path: helperPath, version, text: java },
        { path: cssPath, version, text: originalCss + '\nh1 { color: rgb(12, 34, 56); }\n' }
      ];
      await replace(buffers(1, 'Unsaved Java and JX'));
      await completed();
      await expect(page.getByRole('heading', { level: 1 })).toHaveText('Unsaved Java and JX');
      await expect(page.getByRole('heading', { level: 1 })).toHaveCSS('color', 'rgb(12, 34, 56)');
      await expect(count).toHaveText('1');
      expect(await readFile(path.join(project, sourcePath), 'utf8')).toBe(original);
      expect(await readFile(path.join(project, cssPath), 'utf8')).toBe(originalCss);
      await expect(access(path.join(project, helperPath))).rejects.toThrow();
      await replace(buffers(2, '', helper('wrong').replace('return "wrong";', 'return 123;')));
      const broken = await completed('FAILED');
      expect(broken.problems.some(problem => problem.path === helperPath && problem.end > problem.start)).toBe(true);
      await expect(page.getByRole('heading', { level: 1 })).toHaveText('Unsaved Java and JX');
      // New complete snapshots supersede old compiler work and old diagnostics.
      for (let version = 3; version <= 12; version++) await replace(buffers(version, 'Newest ' + version));
      expect((await completed()).problems).toEqual([]);
      await expect(page.getByRole('heading', { level: 1 })).toHaveText('Newest 12');
      await expect(count).toHaveText('1');
      expect((await request('REPLACE', buffers(1, 'stale'), { revision: revision + 1 })).status).toBe(409);
      expect((await request('REPLACE', [{ path: '../outside.java', version: 1, text: 'bad' }],
        { revision: revision + 1 })).status).toBe(400);
      await writeFile(path.join(project, sourcePath), original.replace('Two counters. One Java application.', 'Latest saved source'));
      await expect(page.getByRole('heading', { level: 1 })).toHaveText('Newest 12');
      expect((await request('RELEASE')).status).toBe(200);
      await expect(page.getByRole('heading', { level: 1 })).toHaveText('Latest saved source');
      await expect(count).toHaveText('1');
      await expect(page.getByRole('heading', { level: 1 })).not.toHaveCSS('color', 'rgb(12, 34, 56)');
      await expect(access(path.join(project, helperPath))).rejects.toThrow();
      const log = await readFile(path.join(project, 'development.log'), 'utf8');
      expect((log.match(/Building JX browser assets with/g) || []).length).toBe(1);
      expect(log).not.toContain('fallback');
    }, { mode: 'fast' });
  });
}
