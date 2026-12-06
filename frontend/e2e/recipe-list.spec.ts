import { test, expect } from '@playwright/test';
import { randomUUID } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { join } from 'node:path';

test('private catalog paginates, refreshes, opens details and clears on actor changes', async ({ page }, testInfo) => {
  test.skip(process.env.RECIPE_E2E_REAL_API !== 'true', 'Requires the real local API.');
  test.setTimeout(90_000);
  const ids: string[] = [];
  const prefix = `Catálogo ${randomUUID()}`;
  try {
    for (let i = 0; i < 21; i++) {
      const response = await page.request.post('/api/v1/me/recipes/from-text', {
        headers: { 'X-Dev-User': 'dev-user-a' },
        data: { text: `${prefix} ${i}\nSynthetic private content`, source: { type: 'EXTERNAL', sourceName: 'Libro ' + 'cocina'.repeat(28) } },
      });
      expect(response.status()).toBe(201);
      ids.push((await response.json()).recipeId);
    }
    await page.goto('/');
    await expect(page).toHaveURL('/recipes');
    await page.getByLabel('Usuario de prueba').selectOption('dev-user-a');
    const cards = page.locator('.recipe-card');
    await expect(cards).toHaveCount(20);
    await page.getByRole('button', { name: 'Cargar más', exact: true }).click();
    // The local API may also contain pre-existing user recipes. Assert our known IDs only.
    for (let pages = 0; pages < 10 && await page.getByRole('button', { name: 'Cargar más', exact: true }).isVisible(); pages++) {
      await page.getByRole('button', { name: 'Cargar más', exact: true }).click();
    }
    await expect(cards.filter({ hasText: prefix })).toHaveCount(21);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    if (process.env.RECIPE_UI_SCREENSHOTS) await page.screenshot({ path: join(process.env.RECIPE_UI_SCREENSHOTS, `${testInfo.project.name}-list.png`), fullPage: true });
    await page.getByRole('button', { name: 'Actualizar', exact: true }).click();
    await expect(cards).toHaveCount(20);
    await cards.filter({ hasText: prefix }).first().click();
    await expect(page).toHaveURL(/\/recipes\/[^/]+$/);
    await expect(page.getByRole('heading', { level: 1 })).toContainText(prefix);
    await page.getByRole('link', { name: /Volver a mis recetas/ }).click();
    await expect(cards).toHaveCount(20);
    await page.getByLabel('Usuario de prueba').selectOption('dev-user-b');
    await expect(cards.filter({ hasText: prefix })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Actualizar', exact: true })).toBeEnabled();
    await page.getByLabel('Usuario de prueba').selectOption('');
    await expect(cards).toHaveCount(0);
    expect(await page.evaluate(() => ({ local: localStorage.length, session: sessionStorage.length }))).toEqual({ local: 0, session: 0 });
  } finally {
    const env: NodeJS.ProcessEnv = { ...process.env, AWS_ACCESS_KEY_ID: 'local', AWS_SECRET_ACCESS_KEY: 'local', AWS_EC2_METADATA_DISABLED: 'true' };
    delete env.AWS_PROFILE;
    delete env.AWS_SESSION_TOKEN;
    for (const id of ids) {
      const operations = [
        { PK: { S: `RECIPE#${id}` }, SK: { S: 'META' } },
        { PK: { S: 'USER#dev-user-a' }, SK: { S: `OWNED_RECIPE#${id}` } },
      ].map(Key => ({ Delete: { TableName: process.env.RECIPE_E2E_TABLE ?? 'recipe-app-local', Key,
        ConditionExpression: 'recipeId = :id', ExpressionAttributeValues: { ':id': { S: id } } } }));
      execFileSync('aws', ['dynamodb', 'transact-write-items', '--endpoint-url', 'http://127.0.0.1:8000', '--region', 'eu-south-2', '--no-cli-pager', '--transact-items', JSON.stringify(operations)], { env, timeout: 30_000, stdio: 'pipe' });
    }
  }
});
