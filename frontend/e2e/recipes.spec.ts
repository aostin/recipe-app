import { test, expect } from '@playwright/test';
import { randomUUID } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { join } from 'node:path';

test('form labels, validation and layout work at each viewport', async ({ page }) => {
  await page.goto('/recipes/new');
  await expect(page.getByRole('button', { name: 'Crear borrador' })).toBeDisabled();
  await page.getByLabel('Usuario de prueba').selectOption('dev-user-a');
  await page.getByRole('button', { name: 'Crear borrador' }).click();
  await expect(page.getByRole('alert')).toContainText('Revisa los campos');
  await expect(page.getByRole('textbox', { name: /Texto de la receta/ })).toBeFocused();
  await page.getByLabel('¿De dónde viene esta receta?').selectOption('EXTERNAL');
  await expect(page.getByLabel('Enlace de la fuente')).toBeVisible();
  await expect(page.getByLabel('Nombre de la fuente')).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
});

test('create, edit, confirm, saved listing, reload and isolation against the real local API', async ({ page }, testInfo) => {
  test.skip(process.env.RECIPE_E2E_REAL_API !== 'true', 'Start Quarkus/DynamoDB Local and set RECIPE_E2E_REAL_API=true for actual integration.');
  const title = `Prueba UI ${randomUUID()}`;
  let recipeId: string | undefined;
  try {
    await page.goto('/recipes/new');
    await page.getByLabel('Usuario de prueba').selectOption('dev-user-a');
    await page.getByRole('textbox', { name: /Texto de la receta/ }).fill(`${title}\n300 g de lentejas\nCocer con verduras.`);
    if (process.env.RECIPE_UI_SCREENSHOTS) await page.screenshot({ path: join(process.env.RECIPE_UI_SCREENSHOTS, `${testInfo.project.name}-new.png`), fullPage: true });
    const created = page.waitForResponse(response => response.url().endsWith('/api/v1/me/recipes/from-text') && response.request().method() === 'POST');
    await page.getByRole('button', { name: 'Crear borrador' }).click();
    const response = await created;
    expect(response.status()).toBe(201);
    const recipe = await response.json();
    recipeId = recipe.recipeId;
    expect(recipe.ownerId).toBe('dev-user-a');
    await expect(page).toHaveURL(`/recipes/${recipeId}/edit`);
    await expect(page.getByLabel('Título de la receta')).toHaveValue(title);
    await page.getByRole('button', {name: 'Añadir ingrediente'}).click();
    await page.getByLabel('Ingrediente 1', {exact: true}).fill('Lentejas');
    await page.getByLabel('Cantidad · ingrediente 1').fill('300');
    await page.getByLabel('Unidad · ingrediente 1').fill('g');
    await page.getByLabel('Autor o autora').fill('Ana');
    const partial = page.waitForResponse(response => response.request().method() === 'PUT');
    await page.getByRole('button', {name: 'Guardar borrador'}).click();
    expect((await partial).status()).toBe(200);
    await expect(page).toHaveURL(`/recipes/${recipeId}`);
    await page.getByRole('link', {name: 'Editar receta'}).click();
    await page.getByRole('button', {name: 'Añadir paso'}).click();
    await page.getByLabel('Preparación · paso 1').fill('Cocer con verduras.');
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    if (process.env.RECIPE_UI_SCREENSHOTS) await page.screenshot({path: join(process.env.RECIPE_UI_SCREENSHOTS, `${testInfo.project.name}-editor.png`), fullPage: true});
    // Cancelling actor changes preserves the current private edits.
    page.once('dialog', dialog => dialog.dismiss());
    await page.getByLabel('Usuario de prueba').selectOption('dev-user-b');
    await expect(page.getByLabel('Usuario de prueba')).toHaveValue('dev-user-a');
    await expect(page.getByLabel('Preparación · paso 1')).toHaveValue('Cocer con verduras.');
    const confirmed = page.waitForResponse(response => response.url().endsWith('/confirm'));
    await page.getByRole('button', {name: 'Confirmar receta'}).click();
    const confirmedResponse = await confirmed;
    expect(confirmedResponse.status()).toBe(200);
    expect((await confirmedResponse.json()).lifecycle).toBe('SAVED');
    await expect(page).toHaveURL(`/recipes/${recipeId}`);
    await expect(page.getByText('Guardada', {exact: true})).toBeVisible();
    await page.getByRole('link', {name: 'Editar receta'}).click();
    await expect(page.getByRole('button', {name: 'Confirmar receta'})).toHaveCount(0);
    await page.getByLabel('Notas · ingrediente 1').fill('Al gusto');
    await page.getByRole('button', {name: 'Guardar cambios'}).click();
    await expect(page).toHaveURL(`/recipes/${recipeId}`);
    await expect(page.getByText('Al gusto', {exact: true})).toBeVisible();
    await expect(page.getByText('Ana', {exact: true})).toBeVisible();
    await page.getByRole('link', {name: /Volver a mis recetas/}).click();
    await expect(page).toHaveURL('/recipes?view=PRIVATE');
    const card = page.locator('.recipe-card').filter({hasText: title});
    await expect(async () => {
      if (!await card.isVisible()) await page.getByRole('button', {name: 'Actualizar', exact: true}).click();
      await expect(card).toBeVisible();
    }).toPass();
    await card.click();
    await expect(page).toHaveURL(`/recipes/${recipeId}`);
    await expect(page.getByRole('heading', { name: title, exact: true })).toBeVisible();
    await expect(page.getByText('Privada', { exact: true })).toBeVisible();
    await expect(page.getByText('300 g Lentejas', {exact: true})).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    if (process.env.RECIPE_UI_SCREENSHOTS) await page.screenshot({ path: join(process.env.RECIPE_UI_SCREENSHOTS, `${testInfo.project.name}-detail.png`), fullPage: true });
    await page.reload();
    await expect(page.getByLabel('Usuario de prueba')).toHaveValue('');
    await page.getByLabel('Usuario de prueba').selectOption('dev-user-a');
    await expect(page.getByRole('heading', { name: title, exact: true })).toBeVisible();
    await page.getByLabel('Usuario de prueba').selectOption('dev-user-b');
    await expect(page.getByRole('alert')).toContainText('No encontramos esta receta');
    await expect(page.getByRole('heading', { name: title, exact: true })).toHaveCount(0);
    await page.getByLabel('Usuario de prueba').selectOption('');
    await expect(page.getByRole('alert')).toHaveCount(0);
    expect(await page.evaluate(() => ({ local: localStorage.length, session: sessionStorage.length }))).toEqual({ local: 0, session: 0 });
  } finally {
    if (recipeId) {
      // Remove only this test's known synthetic rows; never scan or delete a table.
      const operations = [
        { PK: { S: `RECIPE#${recipeId}` }, SK: { S: 'META' } },
        { PK: { S: 'USER#dev-user-a' }, SK: { S: `OWNED_RECIPE#${recipeId}` } },
      ].map(Key => ({ Delete: { TableName: process.env.RECIPE_E2E_TABLE ?? 'recipe-app-local', Key,
        ConditionExpression: 'recipeId = :id', ExpressionAttributeValues: { ':id': { S: recipeId } } } }));
      const env: NodeJS.ProcessEnv = { ...process.env, AWS_ACCESS_KEY_ID: 'local', AWS_SECRET_ACCESS_KEY: 'local', AWS_EC2_METADATA_DISABLED: 'true' };
      delete env.AWS_PROFILE;
      delete env.AWS_SESSION_TOKEN;
      execFileSync('aws', ['dynamodb', 'transact-write-items', '--endpoint-url', 'http://127.0.0.1:8000', '--region', 'eu-south-2', '--no-cli-pager', '--transact-items', JSON.stringify(operations)], { env, timeout: 30_000, stdio: 'pipe' });
      console.log(`Removed synthetic recipe and ownership marker: ${recipeId}`);
    }
  }
});
