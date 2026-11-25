import {test, expect, interaction} from './bench.js';

test('component-clones: typed component copies preserve state, replace props and transfer refs without mutating the original', async ({page, open}) => {
  await open('component-clones');
  const functional = page.getByTestId('cloned-function'), nativeClass = page.getByTestId('cloned-class');
  await page.evaluate(() => { globalThis.__clonedNodes = ['cloned-function', 'cloned-class'].map(id => document.querySelector('[data-testid="' + id + '"]')); });
  const sameNodes = () => page.evaluate(() => ['cloned-function', 'cloned-class'].map((id, index) =>
    document.querySelector('[data-testid="' + id + '"]') === globalThis.__clonedNodes[index]));
  await interaction('clone-component-state', async () => {
    await page.getByRole('button', {name: 'Increment functional clone', exact: true}).click();
    await page.getByRole('button', {name: 'Increment class clone', exact: true}).click();
    await expect(functional.locator('output')).toHaveText('before:1');
    await expect(nativeClass.locator('output')).toHaveText('before:1');
    await page.getByRole('button', {name: 'Remember cloned class', exact: true}).click();
    await page.getByRole('button', {name: 'Change clone props', exact: true}).click();
    await expect(functional.locator('output')).toHaveText('after:1');
    await expect(nativeClass.locator('output')).toHaveText('after:1');
    expect(await sameNodes()).toEqual([true, true]);
    await expect(page.getByTestId('clone-original')).toHaveText('before:functional-stable;before:class-stable');
    await expect(page.getByTestId('clone-keys')).toHaveText('functional-stable;class-stable');
  });
  await page.getByRole('button', {name: 'Replace clone children', exact: true}).click();
  await expect(functional.locator('strong')).toHaveText('replacement children');
  await expect(nativeClass.locator('strong')).toHaveText('replacement children');
  await interaction('clone-class-ref', async () => {
    for (const [action, expected] of [
      ['Switch cloned refs', 'false,true,false,true,true'],
      ['Remove cloned refs', 'false,false,false,false,false'],
      ['Restore cloned refs', 'true,false,true,false,true']
    ]) {
      await page.getByRole('button', {name: action, exact: true}).click();
      await page.getByRole('button', {name: 'Inspect clone refs', exact: true}).click();
      await expect(page.getByTestId('clone-inspection')).toHaveText(expected);
      expect(await sameNodes()).toEqual([true, true]);
      await expect(functional.locator('output')).toHaveText('after:1');
      await expect(nativeClass.locator('output')).toHaveText('after:1');
    }
  });
  await page.getByRole('button', {name: 'Reset cloned keys', exact: true}).click();
  await expect(functional.locator('output')).toHaveText('after:0');
  await expect(nativeClass.locator('output')).toHaveText('after:0');
  expect(await sameNodes()).toEqual([false, false]);
  await expect(page.getByTestId('clone-keys')).toHaveText('functional-reset;class-reset');
  await page.getByRole('button', {name: 'Inspect clone refs', exact: true}).click();
  await expect(page.getByTestId('clone-inspection')).toHaveText('true,false,true,false,false');
});
