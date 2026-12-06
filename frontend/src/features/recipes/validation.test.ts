import { describe, expect, it } from 'vitest';
import { codePointLength, emptyForm, toRequest, validateForm } from './validation';

describe('OpenAPI input boundaries', () => {
  it('counts Unicode code points and accepts exactly 20,000 supplementary characters', () => {
    expect(codePointLength('a🥕')).toBe(2);
    expect(validateForm({ ...emptyForm, text: '🥕'.repeat(20_000) })).toEqual({});
    expect(validateForm({ ...emptyForm, text: '🥕'.repeat(20_001) })).toHaveProperty('text');
  });
  it('rejects whitespace using the Java isBlank boundary', () => {
    expect(validateForm({ ...emptyForm, text: '\n\t\u2003\u001c' })).toHaveProperty('text');
    expect(validateForm({ ...emptyForm, text: '\u00a0' })).toEqual({});
  });
  it('checks individual provenance limits in code points', () => {
    const form = { ...emptyForm, text: 'Sopa', sourceType: 'EXTERNAL' as const, sourceName: '🥕'.repeat(200), sourceAuthor: '🥕'.repeat(200) };
    expect(validateForm(form)).toEqual({});
    expect(validateForm({ ...form, sourceAuthor: form.sourceAuthor + 'a' })).toHaveProperty('sourceAuthor');
    expect(validateForm({ ...form, sourceName: form.sourceName + 'a' })).toHaveProperty('sourceName');
    expect(validateForm({ ...form, sourceUrl: 'https://example.com/' + 'a'.repeat(2048) })).toHaveProperty('sourceUrl');
  });
  it('omits empty optional fields and never changes the original recipe text', () => {
    expect(toRequest({ ...emptyForm, text: '  Sopa\n', sourceType: 'EXTERNAL', sourceUrl: '  ', sourceName: ' Libro ', sourceAuthor: '' }))
      .toEqual({ text: '  Sopa\n', source: { type: 'EXTERNAL', sourceName: 'Libro' } });
    expect(toRequest({ ...emptyForm, text: 'Sopa', sourceUrl: 'https://example.com', sourceName: 'Stale hidden field' }))
      .toEqual({ text: 'Sopa', source: { type: 'ORIGINAL' } });
  });
  it('rejects unsafe source schemes but permits an external draft without a URL', () => {
    expect(validateForm({ ...emptyForm, text: 'Sopa', sourceType: 'EXTERNAL', sourceUrl: 'javascript:alert(1)' })).toHaveProperty('sourceUrl');
    expect(validateForm({ ...emptyForm, text: 'Sopa', sourceType: 'EXTERNAL' })).toEqual({});
  });
});
