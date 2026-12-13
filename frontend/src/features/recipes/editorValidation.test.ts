import { describe, expect, it } from 'vitest';
import { recipeFixture } from '../../test/recipeFixture';
import { blankIngredient, editablePayload, editorForm, validateEditor } from './editorValidation';

describe('editable recipe transport validation', () => {
  it('allows an incomplete draft, including blank rows, while confirmation requires complete content', () => {
    const form = { ...editorForm(recipeFixture), title: '', ingredients: [blankIngredient()], steps: [''] };
    expect(validateEditor(form, false)).toEqual({});
    expect(validateEditor(form, true)).toMatchObject({ title: expect.any(String), 'ingredients.0.rawText': expect.any(String), 'steps.0': expect.any(String) });
    expect(editablePayload(form)).toEqual({title: '', ingredients: [{rawText: ''}], steps: [{order: 1, instruction: ''}], provenance: {type: 'ORIGINAL'}});
  });
  it.each(['0', '-1', 'NaN', 'Infinity', '1e3', '1,5', '0.0001', '1.2345', '1000000'])('rejects invalid quantity %s without rounding', quantity => {
    const form = {...editorForm(recipeFixture), ingredients: [{...blankIngredient(), quantity}]};
    expect(validateEditor(form, false)['ingredients.0.quantity']).toBeTruthy();
  });
  it('omits empty quantity and converts validated decimal strings explicitly', () => {
    const form = {...editorForm(recipeFixture), ingredients: [blankIngredient(), {...blankIngredient(), rawText: 'Agua', quantity: '999999.999'}]};
    expect(validateEditor(form, false)).toEqual({});
    expect(editablePayload(form).ingredients).toEqual([{rawText: ''}, {rawText: 'Agua', quantity: 999999.999}]);
  });
  it('counts Unicode code points and all editable UTF-8 strings including provenance type', () => {
    const base = {...editorForm(recipeFixture), title: '🍲'.repeat(200)};
    expect(validateEditor(base, false)).toEqual({});
    expect(validateEditor({...base, title: base.title + '🍲'}, false).title).toBeTruthy();
    // ORIGINAL contributes 8 bytes; 16 * 4000 + 1528 + 8 = 65536.
    const boundary = {...editorForm(recipeFixture), title: '', steps: [...Array<string>(16).fill('a'.repeat(4000)), 'a'.repeat(1528)]};
    expect(validateEditor(boundary, false)).toEqual({});
    expect(validateEditor({...boundary, steps: [...boundary.steps.slice(0, -1), 'a'.repeat(1529)]}, false).form).toBeTruthy();
  });
  it('preserves substantive optional strings and matches Java whitespace semantics', () => {
    const form = {...editorForm(recipeFixture), title: '\u00a0', ingredients: [{...blankIngredient(), name: '\u00a0', notes: '  keep spaces  '}], steps: ['\u00a0'], sourceType: 'EXTERNAL' as const, sourceName: '\u00a0', sourceAuthor: '  Ana  '};
    expect(validateEditor(form, true)).toEqual({});
    expect(editablePayload(form)).toMatchObject({ingredients: [{name: '\u00a0', notes: '  keep spaces  '}], provenance: {sourceName: '\u00a0', sourceAuthor: '  Ana  '}});
    expect(validateEditor({...form, sourceUrl: ' https://example.com'}, false).sourceUrl).toBeTruthy();
  });
  it.each([false, true])('preserves ORIGINAL metadata through %s title-only round trip', changeTitle => {
    const recipe = {...recipeFixture, provenance: {type: 'ORIGINAL' as const, sourceUrl: 'https://example.com/my-notes', sourceName: 'Family notes', sourceAuthor: '  Ana  '}};
    const form = editorForm(recipe);
    if (changeTitle) form.title = 'New title';
    expect(validateEditor(form, false)).toEqual({});
    expect(editablePayload(form).provenance).toEqual(recipe.provenance);
  });
  it('validates optional provenance fields for ORIGINAL as well as EXTERNAL', () => {
    const form = {...editorForm(recipeFixture), sourceUrl: 'invalid URL', sourceName: 'a'.repeat(201), sourceAuthor: 'a'.repeat(201)};
    expect(validateEditor(form, false)).toMatchObject({sourceUrl: expect.any(String), sourceName: expect.any(String), sourceAuthor: expect.any(String)});
  });
  it('renumbers step order after edits and sends only editable roots', () => {
    expect(editablePayload({...editorForm(recipeFixture), steps: ['Cortar', 'Cocer']})).toMatchObject({steps: [{order: 1, instruction: 'Cortar'}, {order: 2, instruction: 'Cocer'}]});
    expect(Object.keys(editablePayload(editorForm(recipeFixture)))).toEqual(['title', 'ingredients', 'steps', 'provenance']);
  });
});
