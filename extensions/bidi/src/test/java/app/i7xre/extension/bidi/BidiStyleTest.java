/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.i7xre.extension.bidi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.pm.ApplicationInfo;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.TextDirectionHeuristic;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE)
public class BidiStyleTest {
    private static final int LTR = 1;
    private static final int RTL = 2;
    private static final int CONTENT = 3;

    @Test
    public void textThatOpensWithAnRtlLetterIsRtl() {
        for (String text : Arrays.asList("مرحبا", "انا احب minecraft", "אני אוהב minecraft", "من minecraft را دوست دارم", "👏 مرحبا\n\n123",
                "25 ألف ممرض", "مرحبا hello there my friend", "@user.name بالضبط", "@2pac @some.long_name.1 هلا", "#BTS رائع", "𞤀𞤣𞤤𞤢𞤥 Pulaar",
                "باري Barry", "مرحبا OpenAI\n\n😀\n\nقال")) {
            assertEquals(text, RTL, BidiStyle.textDirection(LTR, text));
        }
    }

    /** The languages that the README names. */
    @Test
    public void everyNamedLanguageIsRtl() {
        for (String text : Arrays.asList(
                "لعبتي المفضلة هي minecraft!", // Arabic
                "המשחק האהוב עליי הוא minecraft!", // Hebrew
                "بازی مورد علاقه من minecraft است!", // Persian
                "میرا پسندیدہ کھیل minecraft ہے!", // Urdu
                "حەزم لە minecraft ە!", // Kurdish (Sorani)
                "زما خوښه لوبه minecraft ده!", // Pashto
                "منهنجي پسنديده راند minecraft آهي!", // Sindhi
                "مەن minecraft نى ياخشى كۆرىمەن!", // Uyghur
                "مینوں minecraft پسند اے!", // Punjabi (Shahmukhi)
                "مےٚ چھُ minecraft پسند!", // Kashmiri
                "איך האָב ליב minecraft!", // Yiddish
                "އަހަރެން minecraft ކުޅެން!", // Dhivehi (Thaana)
                "ܐܢܐ ܪܚܡ ܐܢܐ minecraft!", // Syriac
                "ߒߞߏ minecraft!", // N'Ko
                "𞤀𞤣𞤤𞤢𞤥 minecraft!")) { // Fulani (Adlam)
            assertEquals(text, RTL, BidiStyle.textDirection(LTR, text));
            assertTrue(text, isRtl(BidiStyle.PARAGRAPHS, text));
            assertTrue(text, isRtl(BidiStyle.FEED_PARAGRAPHS, text));
            assertEquals("\u2067" + text + "\u2069 ·", BidiStyle.inboxPreview(text + " ·"));
        }
    }

    @Test
    public void textWithMostlyRtlWordsIsRtl() {
        for (String text : Arrays.asList("minecraft هي لعبتي", "🚨 OpenAI تنهي دعم أجهزة Mac بمعالجات Intel", "OpenAI تنهي الدعم",
                "HTML و CSS: تصميم و إنشاء مواقع الويب", "GTA זה המשחק הכי טוב", "https://example.com شوف", "@user hello مرحبا بك",
                "OpenAI تنهي الدعم\n\nمرحبا", "OpenAI تنهي الدعم\nhttps://example.com/\nمرحبا بكم جميعا")) {
            assertEquals(text, RTL, BidiStyle.textDirection(LTR, text));
        }
        for (String text : Arrays.asList("minecraft هي لعبتي", "OpenAI تنهي الدعم")) {
            assertTrue(text, isRtl(BidiStyle.PARAGRAPHS, text));
            assertTrue(text, isRtl(BidiStyle.FEED_PARAGRAPHS, "name " + text));
            assertEquals("\u2067" + text + "\u2069 ·", BidiStyle.inboxPreview(text + " ·"));
        }
    }

    @Test
    public void halfOfTheWordsAreEnoughInAnRtlText() {
        String post = "OneUI7 Beta 3 بعد دقائق 😉";
        assertEquals(LTR, BidiStyle.textDirection(LTR, post));
        assertEquals(RTL, BidiStyle.textDirection(LTR, post + "\n\nجاهزين؟"));
        assertEquals(CONTENT, BidiStyle.textDirection(LTR, "Game of Thrones أفضل مسلسل\n\nجاهزين؟"));
        String caption = BidiStyle.appendCaption(new SpannableStringBuilder("name "), post + "\nجاهزين؟").toString();
        assertEquals("name \u200F" + post + "\n\u200Fجاهزين؟", caption);
        assertTrue(isRtl(BidiStyle.FEED_PARAGRAPHS, caption.split("\n")[0]));
        // A link alone has no RTL word, so it keeps its order.
        assertEquals(CONTENT, BidiStyle.textDirection(LTR, "الرابط:\nhttps://example.com/"));
    }

    @Test
    public void otherTextThatOpensWithALatinLetterIsLeftAlone() {
        for (String text : Arrays.asList("Barry باري", "I love my كبسة ومندي", "See you in جدة on Friday", "Dinner with محمد وسارة",
                "Game of Thrones أفضل مسلسل", "Add to cart ما يضبط", "25 iPhone وصلت", "sales@example.com تواصل", "@user hello مرحبا",
                "You: كيف الحال يا شباب", "sam_1 commented: ما شاء الله 2027!", "\u2068sam_1\u2069 mentioned you in a comment: ما شاء الله تبارك الله",
                "é مرحبا")) {
            assertEquals(text, LTR, BidiStyle.textDirection(LTR, text));
            assertFalse(text, isRtl(BidiStyle.PARAGRAPHS, text));
            assertSame(text, BidiStyle.inboxPreview(text));
        }
    }

    @Test
    public void paragraphsOfBothKindsFollowTheirOwnLetter() {
        for (String text : Arrays.asList("مرحبا\nhello", "hello\nمرحبا", "Hello my dear old friends\nOpenAI تنهي الدعم")) {
            assertEquals(text, CONTENT, BidiStyle.textDirection(LTR, text));
        }
        // CONTENT would put the second paragraph on the left.
        assertEquals(RTL, BidiStyle.textDirection(LTR, "مرحبا\nOpenAI تنهي الدعم\nhello"));
    }

    @Test
    public void eachLaidOutParagraphHasItsOwnDirection() {
        for (TextDirectionHeuristic heuristic : Arrays.asList(BidiStyle.PARAGRAPHS, BidiStyle.FEED_PARAGRAPHS)) {
            for (String text : Arrays.asList("مرحبا", "@user مرحبا", "#مرحبا", "مرحبا hello there my friend")) {
                assertTrue(text, isRtl(heuristic, text));
            }
            for (String text : Arrays.asList("", "hello world", "123 😀", "Our shop is called ورد, visit us", "OpenAI تنهي")) {
                assertFalse(text, isRtl(heuristic, text));
            }
            // Only the given range counts.
            assertFalse(heuristic.isRtl("مرحبا\nhello", 6, 5));
            assertFalse(heuristic.isRtl("مرحبا\nhello".toCharArray(), 6, 5));
        }
    }

    @Test
    public void accountNameThatOpensACaptionDoesNotCount() {
        for (String text : Arrays.asList("alarabiya 25 ألف ممرض", "alarabiya \"لم يكمل\"", "a_very.long_account.name1 هلا", "sam مبروك!")) {
            assertTrue(text, isRtl(BidiStyle.FEED_PARAGRAPHS, text));
        }
        assertTrue(isRtl(BidiStyle.FEED_PARAGRAPHS, "\u200E_a.very_long_account_name_\u200E \u200Fهلا"));
        assertFalse(isRtl(BidiStyle.FEED_PARAGRAPHS, "\u200Ename\u200E hello \u200F… more"));
        assertFalse(isRtl(BidiStyle.FEED_PARAGRAPHS, "alarabiya Learn the word سلام today"));
        assertTrue(isRtl(BidiStyle.FEED_PARAGRAPHS, "alarabiya minecraft هي لعبتي"));
        // No letter outside the names, only the mark of "… more".
        assertFalse(isRtl(BidiStyle.FEED_PARAGRAPHS, "\u200Ename\u200E 😍 #love \u200F… more"));
        // A later line that opens the same way is not an account name.
        String caption = BidiStyle.appendCaption(new SpannableStringBuilder("name "), "Hi\nlearn سلام today\n25 ألف").toString();
        assertEquals("name Hi\n\u200Elearn سلام today\n\u200F25 ألف", caption);
        assertFalse(isRtl(BidiStyle.FEED_PARAGRAPHS, caption.split("\n")[1]));
        assertTrue(isRtl(BidiStyle.FEED_PARAGRAPHS, caption.split("\n")[2]));
    }

    @Test
    public void moreAndLessAreNotPartOfTheCaption() {
        for (String label : Arrays.asList(" \u2063أقل", " \u2063less", " \u200F… المزيد", " \u200F… more")) {
            assertFalse(label, isRtl(BidiStyle.FEED_PARAGRAPHS, "#NASA #Space" + label));
            assertFalse(label, isRtl(BidiStyle.FEED_PARAGRAPHS, "hello" + label));
            assertTrue(label, isRtl(BidiStyle.FEED_PARAGRAPHS, "#NASA مرحبا" + label));
            assertTrue(label, isRtl(BidiStyle.FEED_PARAGRAPHS, "#عرب #Space" + label));
            // A line without letters goes with its label, as without the patch.
            assertEquals(label, label.matches(".*[أ-ي]"), isRtl(BidiStyle.FEED_PARAGRAPHS, "😍 25" + label));
        }
    }

    @Test
    public void rtlCaptionIsKeptApartFromTheAccountName() {
        for (String text : Arrays.asList("25 ألف ممرض", "\"لم يكمل\"\nhello", "مرحبا", "OpenAI تنهي الدعم")) {
            assertEquals(text, "\u200F", startOfCaption(text));
        }
        for (String text : Arrays.asList("", "hello", "25 things", "Learn the word سلام today")) {
            assertEquals(text, "", startOfCaption(text));
        }
    }

    private static String startOfCaption(String caption) {
        SpannableStringBuilder start = new SpannableStringBuilder();
        BidiStyle.appendCaption(start, caption);
        return start.toString().replace(caption, "");
    }

    @Test
    public void latinNamesInAnRtlCaptionKeepTheirSign() {
        SpannableStringBuilder start = new SpannableStringBuilder("name ");
        BidiStyle.appendCaption(start, "مع @user و#BTS و#كأس، a@b.com\n@x");
        assertEquals("name \u200Fمع \u200E@user\u200E و\u200E#BTS\u200E و#كأس، a@b.com\n\u200E@x\u200E", start.toString());
        assertEquals("hi\n\u200Fمع \u200E@x\u200E", BidiStyle.appendCaption(new SpannableStringBuilder(), "hi\nمع @x").toString());
        assertEquals("hi @x", BidiStyle.appendCaption(new SpannableStringBuilder(), "hi @x").toString());
        assertTrue(isRtl(BidiStyle.FEED_PARAGRAPHS, "\u200E@a \u200E@b \u200E@c \u200E@d \u200E@e \u200E@f هلا"));
    }

    @Test
    public void longTextIsFast() {
        char[] word = new char[20000];
        for (String unit : Arrays.asList("a", "a ", "a.", "a-", "@a", "ا", "ا ", "a ا ", "😀", "www.", "@", "\n", "a\n", "1.", ".")) {
            for (int i = 0; i < word.length; i++) word[i] = unit.charAt(i % unit.length());
            String text = "ا " + new String(word) + "ا";
            long start = System.nanoTime();
            BidiStyle.textDirection(LTR, text);
            isRtl(BidiStyle.FEED_PARAGRAPHS, text);
            assertTrue(unit, System.nanoTime() - start < 1_000_000_000L);
        }
    }

    private static boolean isRtl(TextDirectionHeuristic heuristic, String text) {
        boolean rtl = heuristic.isRtl(text, 0, text.length());
        assertEquals(rtl, heuristic.isRtl(text.toCharArray(), 0, text.length()));
        return rtl;
    }

    @Test
    public void rtlTextStartsOnTheRightOfAnyBox() {
        RuntimeEnvironment.getApplication().getApplicationInfo().flags |= ApplicationInfo.FLAG_SUPPORTS_RTL;
        for (int gravity : new int[] {Gravity.START, Gravity.LEFT, Gravity.CENTER_HORIZONTAL}) {
            TextView box = new TextView(RuntimeEnvironment.getApplication());
            box.setGravity(gravity);
            int alignment = box.getTextAlignment();
            BidiStyle.followText(box);
            box.setText("مرحبا", TextView.BufferType.EDITABLE);
            assertEquals(gravity == Gravity.CENTER_HORIZONTAL ? alignment : View.TEXT_ALIGNMENT_TEXT_START, box.getTextAlignment());
            box.setText("مرحبا بك");
            box.setText("hello");
            assertEquals(alignment, box.getTextAlignment());
        }
    }

    @Test
    public void aBoxHasOneSideUnlessItsLinesDiffer() {
        RuntimeEnvironment.getApplication().getApplicationInfo().flags |= ApplicationInfo.FLAG_SUPPORTS_RTL;
        TextView box = new TextView(RuntimeEnvironment.getApplication());
        BidiStyle.followText(box);
        box.setText("مرحبا\n\n😀", TextView.BufferType.EDITABLE);
        assertEquals(View.TEXT_DIRECTION_RTL, box.getTextDirection());
        for (String text : Arrays.asList("مرحبا\nhello", "I love my كبسة ومندي", "")) {
            box.setText(text);
            assertEquals(text, View.TEXT_DIRECTION_FIRST_STRONG, box.getTextDirection());
        }
    }

    @Test
    public void aBoxWaitsForTheEndOfAWord() {
        RuntimeEnvironment.getApplication().getApplicationInfo().flags |= ApplicationInfo.FLAG_SUPPORTS_RTL;
        TextView box = new TextView(RuntimeEnvironment.getApplication());
        BidiStyle.followText(box);
        box.setText("", TextView.BufferType.EDITABLE);
        Editable text = box.getEditableText();
        for (char letter : "minecraft هي لعبتي".toCharArray()) {
            text.append(letter);
            assertEquals(text.toString(), View.TEXT_DIRECTION_FIRST_STRONG, box.getTextDirection());
        }
        text.append('!');
        assertEquals(View.TEXT_DIRECTION_RTL, box.getTextDirection());
        text.clear();
        text.append('م');
        assertEquals(View.TEXT_DIRECTION_RTL, box.getTextDirection());
        text.replace(0, 1, "مرحبا بك");
        for (int i = 0; i < 4; i++) {
            text.insert(i, "new ".substring(i, i + 1));
            assertEquals(text.toString(), View.TEXT_DIRECTION_RTL, box.getTextDirection());
        }
    }

    @Test
    public void inboxPreviewKeepsItsDotLast() {
        String preview = BidiStyle.inboxPreview("انا احب minecraft ·");
        assertEquals("\u2067انا احب minecraft\u2069 ·", preview);
        assertEquals(LTR, BidiStyle.textDirection(LTR, preview));
        assertEquals("\u2067مرحبا\u2069", BidiStyle.inboxPreview("مرحبا"));
        assertEquals("\u2067مرحبا hello there my friend\u2069 ·", BidiStyle.inboxPreview("مرحبا hello there my friend ·"));
        assertEquals("hello ·", BidiStyle.inboxPreview("hello ·"));
    }

    @Test
    public void otherTextIsLeftAlone() {
        for (String text : Arrays.asList("", "hello world", "@user 123 😀", "https://example.com")) {
            assertEquals(text, LTR, BidiStyle.textDirection(LTR, text));
        }
        for (int direction = RTL; direction <= 5; direction++) {
            assertEquals(direction, BidiStyle.textDirection(direction, "مرحبا"));
        }
    }
}
