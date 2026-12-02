import {expect,test} from '@playwright/test';

for(const [mode,initial] of Object.entries({above53:9007199254740993n,longmin:-9223372036854775808n,max:(1n<<4096n)-1n,min:-(1n<<4096n)+1n})){
  test('Flight BigInt stays exact and compares by value in Java hooks: '+mode,async({page},info)=>{
    const errors=[];
    page.on('pageerror',error=>errors.push(error.message));
    page.on('console',message=>{if(['error','warning'].includes(message.type()))errors.push(message.text());});
    await page.goto('/?mode=integer&integer='+mode+'&side='+info.project.name);
    await expect(page.getByRole('heading',{name:'Typed Flight BigInt'})).toBeVisible();
    await expect(page.getByTestId('bigint-value')).toHaveText(initial.toString());
    await expect(page.getByTestId('bigint-next')).toHaveText((initial+1n).toString());
    await page.getByRole('button',{name:'Equal BigInt',exact:true}).click();
    await page.getByRole('button',{name:'Inspect BigInt commits',exact:true}).click();
    await expect(page.getByTestId('bigint-inspected')).toHaveText('1:1:0');
    await page.getByRole('button',{name:'Rerender Flight props',exact:true}).click();
    await expect(page.getByTestId('flight-props-pulse')).toHaveText('1');
    await expect(page.getByTestId('bigint-memo')).toHaveText('same');
    await page.getByRole('button',{name:'Inspect BigInt commits',exact:true}).click();
    await expect(page.getByTestId('bigint-inspected')).toHaveText('3:1:0');
    await page.getByRole('button',{name:'Increment BigInt',exact:true}).click();
    await expect(page.getByTestId('bigint-value')).toHaveText((initial+1n).toString());
    await expect(page.getByTestId('bigint-next')).toHaveText((initial+2n).toString());
    await expect(page.getByTestId('bigint-memo')).toHaveText('changed');
    await page.getByRole('button',{name:'Inspect BigInt commits',exact:true}).click();
    await expect(page.getByTestId('bigint-inspected')).toHaveText('5:2:1');
    await page.getByRole('button',{name:'Equal BigInt',exact:true}).click();
    await page.getByRole('button',{name:'Inspect BigInt commits',exact:true}).click();
    await expect(page.getByTestId('bigint-inspected')).toHaveText('6:2:1');
    await expect(page.getByTestId('bigint-scalar-kind')).toHaveText('bigint');
    await page.getByRole('button',{name:'Use Number one',exact:true}).click();
    await expect(page.getByTestId('bigint-scalar-kind')).toHaveText('number');
    await page.getByRole('button',{name:'Use BigInt one',exact:true}).click();
    await expect(page.getByTestId('bigint-scalar-kind')).toHaveText('bigint');
    expect(errors).toEqual([]);
  });
}
