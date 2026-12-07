# Contract limits must match the data representation

**Observed failure.** String.length() counts UTF-16 code units. It rejected 10,001
emoji even though they fit maxLength=20,000 in the contract. substring(0,200) could
split an emoji after 199 letters.

**Correction.** Limits use codePointCount and title truncation uses offsetByCodePoints.
Regression tests cover text, metadata and titles, with additional HTTP verification.

**Decision and trade-off.** Counting code points matches the contract. User-perceived
characters (graphemes, including some emoji sequences) and byte sizes are different
units. They require their own explicit limits if needed. This correction does not
implement grapheme counting.

**Practice question.** “Is your limit measured in bytes, UTF-16 units, code points
or user-perceived characters?” Design boundary cases before limiting user text.

**Evidence.** [Input validation](../../backend/application/src/main/java/dev/recipeapp/application/RecipeService.java)
and [title regression test](../../backend/lambdas/api/src/test/java/dev/recipeapp/api/RecipeFakeTitleTest.java).

[Learning index](../lessons-learned.md)
