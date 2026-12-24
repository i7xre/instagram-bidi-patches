/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.i7xre.extension.bidi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.pm.ApplicationInfo;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextDirectionHeuristic;
import android.text.style.StyleSpan;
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
    public void mostlyRtlTextIsRtl() {
        for (String text : Arrays.asList("مرحبا", "minecraft هي لعبتي المفضلة", "minecraft הוא משחק טוב",
                "minecraft بازی خوبی است", "minecraft بہترین کھیل ہے", "OpenAI تنهي دعم", "@user.name بالضبط",
                "https://example.com/a/long/path شوف هذا", "👏 مرحبا\n\n123",
                "🚨 OpenAI تنهي دعم أجهزة Mac بمعالجات Intel لتطبيقَي ChatGPT وCodex.\n\n💻")) {
            assertEquals(text, RTL, BidiStyle.textDirection(LTR, text));
        }
    }

    @Test
    public void fewRtlLettersFollowTheFirstLetter() {
        for (String text : Arrays.asList("hello my friend قال", "I like the word مرحبا a lot", "مرحبا\nhello my friend",
                "#مرحبا")) {
            assertEquals(text, CONTENT, BidiStyle.textDirection(LTR, text));
        }
        // 4 of 11 letters, and 3 of 9.
        assertEquals(RTL, BidiStyle.textDirection(LTR, "قالت abcdefg"));
        assertEquals(CONTENT, BidiStyle.textDirection(LTR, "قال abcdef"));
    }

    @Test
    public void onlyLettersCount() {
        for (String text : Arrays.asList("OpenAI 😂😂😂😂😂😂😂😂😂😂 تنهي الدعم", "iPhone جَدِيدٌ لِلْبَيْعِ", "Tesla 1,200,000 - 2,500,000 ريال فقط",
                "Kia ........................ وصلت اليوم", "sales@my-company.com تواصل", "shop.example.com/a-long/path هنا",
                "@some.long_name.1 هلا والله", "Pulaar 𞤀𞤣𞤤𞤢𞤥 𞤆𞤵𞤤𞤢𞤪", "Python میخوام یاد بگیرم", "Zoom לא עובד היום", "Google کا نیا فون")) {
            assertEquals(text, RTL, BidiStyle.textDirection(LTR, text));
        }
        for (String text : Arrays.asList("See you in جدة on Friday night", "She said شكرا and smiled at me",
                "The best كبسة recipe you will ever try", "Our shop is called ورد, visit example.com")) {
            assertEquals(text, CONTENT, BidiStyle.textDirection(LTR, text));
        }
    }

    @Test
    public void eachLaidOutParagraphHasItsOwnDirection() {
        for (TextDirectionHeuristic heuristic : Arrays.asList(BidiStyle.PARAGRAPHS, BidiStyle.FEED_PARAGRAPHS)) {
            for (String text : Arrays.asList("مرحبا", "minecraft هي لعبتي", "مرحبا hello there my friend")) {
                assertTrue(text, isRtl(heuristic, text));
            }
            for (String text : Arrays.asList("", "hello world", "123 😀", "Our shop is called ورد, visit us")) {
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
        assertFalse(isRtl(BidiStyle.PARAGRAPHS, "Sam سام"));
    }

    @Test
    public void rtlCaptionIsKeptApartFromTheAccountName() {
        for (String text : Arrays.asList("25 ألف ممرض", "OpenAI تنهي الدعم", "\"لم يكمل\"\nhello", "مرحبا")) {
            assertEquals(text, "\u200F", startOfCaption(text));
        }
        for (String text : Arrays.asList("", "hello", "25 things", "Learn the word سلام today", "hello\nمرحبا")) {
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
        assertEquals("hi\nمع \u200E@x\u200E", BidiStyle.appendCaption(new SpannableStringBuilder(), "hi\nمع @x").toString());
        assertEquals("hi @x", BidiStyle.appendCaption(new SpannableStringBuilder(), "hi @x").toString());
        assertTrue(isRtl(BidiStyle.FEED_PARAGRAPHS, "\u200E@a \u200E@b \u200E@c \u200E@d \u200E@e \u200E@f هلا"));
    }

    @Test
    public void longTextIsFast() {
        char[] word = new char[20000];
        for (String unit : Arrays.asList("a", "a ", "a.", "a-", "@a", "ا", "ا ", "a ا ", "😀", "www.", "a posted ", "sent ", "ed: ")) {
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
    public void mixedNamesKeepTheirOrder() {
        for (String name : Arrays.asList("Sam سام", "Sam سام 🖤", "🖤 José سام", "M. Ali علي", "Dana דנה")) {
            assertEquals(name, CONTENT, BidiStyle.textDirection(LTR, name));
        }
        assertEquals(RTL, BidiStyle.textDirection(LTR, "Sam سام هنا"));
    }

    @Test
    public void englishSentenceThatQuotesRtlTextStaysLtr() {
        String quote = "حسابي بدون صورة وفجأة ارتفع عدد مشاهداته";
        for (String intro : Arrays.asList("f89562921 posted a thread that you might like: ", "sam_1 commented: ",
                "\u200Esam_1\u200E mentioned you in a comment: ", "sam_1, a.b and 3 others liked your comment: ",
                "sam_1 replied to your comment on x_y\u2019s post: ", "sam_1 sent you a message: ")) {
            assertEquals(intro, CONTENT, BidiStyle.textDirection(LTR, intro + quote));
            assertFalse(intro, isRtl(BidiStyle.PARAGRAPHS, intro + quote));
        }
        // The quote's other paragraphs are its own.
        assertTrue(BidiStyle.PARAGRAPHS.isRtl("sam_1 commented: مرحبا\nمرحبا", 23, 5));
        for (String text : Arrays.asList("minecraft: هي لعبتي المفضلة", "tesla model y: السيارة الجديدة", "OpenAI posted: تنهي الدعم",
                "sam_1 commented مرحبا بالجميع", "قال sam_1 commented: مرحبا")) {
            assertEquals(text, RTL, BidiStyle.textDirection(LTR, text));
        }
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
    public void inboxPreviewKeepsItsDotLast() {
        String preview = BidiStyle.inboxPreview("انا احب minecraft ·");
        assertEquals("\u2067انا احب minecraft\u2069 ·", preview);
        assertEquals(LTR, BidiStyle.textDirection(LTR, preview));
        assertEquals("\u2067مرحبا\u2069", BidiStyle.inboxPreview("مرحبا"));
        assertEquals("\u2068مرحبا hello there my friend\u2069 ·", BidiStyle.inboxPreview("مرحبا hello there my friend ·"));
        assertEquals("hello ·", BidiStyle.inboxPreview("hello ·"));
    }

    @Test
    public void notificationTextIsMarkedOnlyWhereAndroidGetsItWrong() {
        assertEquals("\u200FOpenAI تنهي دعم أجهزة Mac", notification("OpenAI تنهي دعم أجهزة Mac"));
        assertEquals("مرحبا بالجميع\n\n\u200FOpenAI هنا\n", notification("مرحبا بالجميع\n\nOpenAI هنا\n"));
        assertEquals("sam_1 commented: \u2067ما شاء الله 2027!\u2069", notification("sam_1 commented: ما شاء الله 2027!"));
        assertEquals("sam_1 commented: \u2068see you in جدة on Friday!\u2069", notification("sam_1 commented: see you in جدة on Friday!"));
        for (String text : Arrays.asList("", "hello", "مرحبا OpenAI", "Sam سام", "sam_1 commented: hello", "See you in جدة on Friday night")) {
            assertSame(text, BidiStyle.notificationText(text));
        }
        assertNull(BidiStyle.notificationText(null));
    }

    private static String notification(String text) {
        CharSequence marked = BidiStyle.notificationText(text);
        assertSame("marked twice", marked, BidiStyle.notificationText(marked));
        return marked.toString();
    }

    @Test
    public void notificationTextKeepsItsStyle() {
        SpannableStringBuilder text = new SpannableStringBuilder("OpenAI تنهي الدعم");
        Object bold = new StyleSpan(Typeface.BOLD);
        text.setSpan(bold, 0, 6, 0);
        Spanned marked = (Spanned) BidiStyle.notificationText(text);
        assertEquals("OpenAI", marked.subSequence(marked.getSpanStart(bold), marked.getSpanEnd(bold)).toString().replace("\u200F", ""));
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
