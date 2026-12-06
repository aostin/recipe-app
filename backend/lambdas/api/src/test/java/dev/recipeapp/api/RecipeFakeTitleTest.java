package dev.recipeapp.api;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeFakeTitleTest {
    @Test void truncatesAtTwoHundredCodePointsWithoutSplittingEmoji() {
        var emoji = "\uD83D\uDE00";
        var expected = "a".repeat(199) + emoji;
        var title = RecipeWiring.fakeTitle(expected + "extra\nsecond line");
        assertEquals(expected, title);
        assertEquals(200, title.codePointCount(0, title.length()));
        assertTrue(Character.isSurrogatePair(title.charAt(199), title.charAt(200)));
        var emojiTitle = RecipeWiring.fakeTitle(emoji.repeat(201));
        assertEquals(emoji.repeat(200), emojiTitle);
        assertEquals(200, emojiTitle.codePointCount(0, emojiTitle.length()));
    }
}
