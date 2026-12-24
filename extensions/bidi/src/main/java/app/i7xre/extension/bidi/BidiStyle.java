/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.i7xre.extension.bidi;

import android.text.Editable;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristic;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BidiStyle {
    // Values of Compose's TextDirection.
    private static final int LTR = 1;
    private static final int RTL = 2;
    private static final int CONTENT = 3;

    /** Share of RTL letters that makes a text RTL, whatever word it opens with. */
    private static final double RTL_SHARE = 0.35;
    private static final char RTL_MARK = '\u200F';
    private static final char LTR_MARK = '\u200E';

    /** Links, addresses, mentions and hashtags say nothing about the language around them. */
    private static final Pattern ENTITIES = Pattern.compile("(?i:https?://|www\\.)\\S+|(?:(?<![A-Za-z0-9_.+-])[A-Za-z0-9_.+-]++@|[@#])[\\p{L}\\p{M}\\p{N}_.-]+"
            + "|(?<![A-Za-z0-9_.-])[A-Za-z0-9_-]++(?:\\.[A-Za-z][A-Za-z0-9_-]++)++(?:/\\S*)?");

    private static final Pattern LATIN_NAME = Pattern.compile("(?<![A-Za-z0-9_.+-])[@#][A-Za-z_](?:[A-Za-z0-9_.]*[A-Za-z0-9_])?");

    /** The account name that opens a caption or a comment preview in the feed. */
    private static final Pattern ACCOUNT_NAME = Pattern.compile("^\u200E?[a-z0-9._]+\u200E?\\s");

    /** A Latin name and one RTL word, such as "Sam سام". Names look like messages here, and this one opens LTR. Android 9 rejects \p{IsLatin}. */
    private static final Pattern MIXED_NAME =
            Pattern.compile("\\P{L}*+\\p{script=Latin}[\\p{script=Latin}\\P{L}]*\\s[\\p{L}\\p{M}]+\\P{L}*+");

    /** An English sentence of Instagram that quotes someone, such as "sam_1 commented: نص". It stays LTR, however long the quote is. */
    private static final Pattern QUOTE_INTRO = Pattern.compile("[\u200E\u200F\u2066-\u2069]*[a-z0-9._]++[\u200E\u200F\u2066-\u2069]*,? "
            + "[A-Za-z0-9._,'\u2019\u200E\u200F\u2066-\u2069 ]{0,120}?(?<= )(?:[a-z]{2,12}ed|sent)(?: [A-Za-z0-9._,'\u2019\u200E\u200F\u2066-\u2069 ]{0,120})?:\\s");

    /** For laid out text: the rule of {@link #textDirection}, for each paragraph. */
    public static final TextDirectionHeuristic PARAGRAPHS = new Paragraphs(false);

    /** The same for the feed, where an account name comes first. */
    public static final TextDirectionHeuristic FEED_PARAGRAPHS = new Paragraphs(true);

    private BidiStyle() {}

    /** Changes only LTR text that has RTL letters. If they are few, each paragraph follows its first letter. */
    public static int textDirection(int direction, String text) {
        // Isolated text is skipped, so the preview below stays LTR.
        if (direction != LTR || !TextDirectionHeuristics.ANYRTL_LTR.isRtl(text, 0, text.length())) return direction;
        return isRtl(text) && !isMixedName(text) ? RTL : CONTENT;
    }

    /** Isolates an inbox preview that has RTL letters, so that the dot after it stays before its time. */
    public static String inboxPreview(String preview) {
        int direction = preview == null ? LTR : textDirection(LTR, preview);
        if (direction == LTR) return preview;
        int dot = preview.endsWith(" ·") ? preview.length() - 2 : preview.length();
        return (direction == RTL ? "\u2067" : "\u2068") + preview.substring(0, dot) + "\u2069" + preview.substring(dot);
    }

    /**
     * Android draws notifications itself, and gives each paragraph the direction of its first letter.
     * Marks are all it can be told with. Text that needs none is returned as it is, also when it comes back marked.
     */
    public static CharSequence notificationText(CharSequence text) {
        if (text == null || !TextDirectionHeuristics.ANYRTL_LTR.isRtl(text, 0, text.length())) return text;

        Matcher intro = QUOTE_INTRO.matcher(text);
        if (intro.lookingAt()) {
            int direction = textDirection(LTR, text.subSequence(intro.end(), text.length()).toString());
            if (direction == LTR) return text;
            return new SpannableStringBuilder(text).insert(intro.end(), direction == RTL ? "\u2067" : "\u2068").append('\u2069');
        }

        if (!isRtl(text) || isMixedName(text)) return text;
        SpannableStringBuilder marked = new SpannableStringBuilder(text);
        for (int end = text.length(), start; end >= 0; end = start - 1) {
            start = TextUtils.lastIndexOf(text, '\n', end - 1) + 1;
            if (start < end && !TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(text, start, end - start)) {
                marked.insert(start, String.valueOf(RTL_MARK));
            }
        }
        return marked.length() == text.length() ? text : marked;
    }

    /** Gives the whole text of a message box one direction, so that an empty or emoji line doesn't move the cursor. */
    public static void followText(TextView box) {
        int gap = Math.round(8 * box.getResources().getDisplayMetrics().density);
        box.setPaddingRelative(box.getPaddingStart(), box.getPaddingTop(), box.getPaddingEnd() + gap, box.getPaddingBottom());
        box.addTextChangedListener(new TextWatcher() {
            private int ownAlignment = View.TEXT_ALIGNMENT_TEXT_START;

            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable text) {
                boolean rtl = isRtl(text);
                box.setTextDirection(rtl ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_FIRST_STRONG);
                // The comment box keeps every line on the left, also in RTL text.
                int alignment = box.getTextAlignment();
                boolean centered = alignment == View.TEXT_ALIGNMENT_CENTER
                        || (box.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.CENTER_HORIZONTAL;
                if (rtl && !centered && alignment != View.TEXT_ALIGNMENT_TEXT_START) {
                    ownAlignment = alignment;
                    box.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);
                } else if (!rtl && alignment == View.TEXT_ALIGNMENT_TEXT_START) {
                    box.setTextAlignment(ownAlignment);
                }
            }
        });
    }

    /**
     * In an RTL caption, the account name before it would pull its first number or Latin word to itself,
     * and the @ or # of a Latin name (or an underscore at its end) would go to the wrong side.
     */
    public static SpannableStringBuilder appendCaption(SpannableStringBuilder start, CharSequence caption) {
        if (!TextDirectionHeuristics.ANYRTL_LTR.isRtl(caption, 0, caption.length())) return start.append(caption);

        int lineEnd = TextUtils.indexOf(caption, '\n');
        if (PARAGRAPHS.isRtl(caption, 0, lineEnd < 0 ? caption.length() : lineEnd)) start.append(RTL_MARK);
        int copied = 0;
        Matcher name = LATIN_NAME.matcher(caption);
        while (name.find()) {
            start.append(caption, copied, name.start()).append(LTR_MARK);
            start.append(caption, name.start(), name.end()).append(LTR_MARK);
            copied = name.end();
        }
        return start.append(caption, copied, caption.length());
    }

    /** Stands in for the constructor of StaticLayout, which has no direction. */
    public static StaticLayout feedLayout(CharSequence text, TextPaint paint, int width, Layout.Alignment alignment,
            float spacingMultiplier, float spacingExtra, boolean includePadding) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                .setAlignment(alignment)
                .setLineSpacing(spacingExtra, spacingMultiplier)
                .setIncludePad(includePadding)
                .setTextDirection(FEED_PARAGRAPHS)
                .build();
    }

    private static String withoutEntities(CharSequence text) {
        return ENTITIES.matcher(text).replaceAll("");
    }

    private static boolean isMixedName(CharSequence text) {
        return MIXED_NAME.matcher(withoutEntities(text)).matches();
    }

    private static boolean isRtl(CharSequence text) {
        if (!TextDirectionHeuristics.ANYRTL_LTR.isRtl(text, 0, text.length()) || QUOTE_INTRO.matcher(text).lookingAt()) return false;
        String words = withoutEntities(text);
        int rtlLetters = 0;
        int letters = 0;
        for (int i = 0, letter; i < words.length(); i += Character.charCount(letter)) {
            letter = words.codePointAt(i);
            if (!Character.isLetter(letter)) continue;
            byte direction = Character.getDirectionality(letter);
            boolean rtl = direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT
                    || direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC;
            if (rtl) rtlLetters++;
            if (rtl || direction == Character.DIRECTIONALITY_LEFT_TO_RIGHT) letters++;
        }
        return rtlLetters > 0 && rtlLetters >= RTL_SHARE * letters;
    }

    private static final class Paragraphs implements TextDirectionHeuristic {
        private final boolean feed;

        Paragraphs(boolean feed) {
            this.feed = feed;
        }

        @Override
        public boolean isRtl(char[] text, int start, int count) {
            return isRtl(new String(text, start, count), 0, count);
        }

        @Override
        public boolean isRtl(CharSequence text, int start, int count) {
            CharSequence paragraph = text.subSequence(start, start + count);
            boolean rtl = feed
                    ? BidiStyle.isRtl(ACCOUNT_NAME.matcher(paragraph).replaceFirst(""))
                    : BidiStyle.isRtl(paragraph) && !isMixedName(paragraph);
            return rtl || TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(text, start, count);
        }
    }
}
