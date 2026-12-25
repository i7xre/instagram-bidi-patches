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

    private static final char RTL_MARK = '\u200F';
    private static final char LTR_MARK = '\u200E';

    /**
     * Mentions and hashtags in Latin letters. A reply opens with one in any language, so they don't set the direction.
     * Android 9 rejects \p{IsLatin}.
     */
    private static final Pattern LATIN_NAME = Pattern.compile("[@#][\\p{script=Latin}\\p{N}_.]+");

    /** What Instagram itself writes before a text, such as "You: " or "sam_1 commented: ". It stays LTR, whatever follows. */
    private static final Pattern INTRO = Pattern.compile("[\u200E\u2066-\u2069]*(?:You|[a-z0-9._]{1,30})[\u200E\u2066-\u2069]*"
            + "(?: [^\u0590-\u08FF\uFB1D-\uFDFF\uFE70-\uFEFC\n]{0,120})?: ");

    /** The names that need marks in a caption. */
    private static final Pattern CAPTION_NAME = Pattern.compile("(?<![A-Za-z0-9_.+-])[@#][A-Za-z_](?:[A-Za-z0-9_.]*[A-Za-z0-9_])?");

    /** A later line of a caption that opens like this would pass for the account name. */
    private static final Pattern LIKE_ACCOUNT_NAME = Pattern.compile("[a-z0-9._]+\\s");

    /** The patch puts it before "less", and here it replaces the mark before "… more". */
    private static final String LABEL_MARK = "\u2063";

    /**
     * What Instagram adds to a caption or a comment preview in the feed: the account name before it, with a mark on both
     * sides or on none, and "more" or "less" after it.
     */
    private static final Pattern FEED_ADDITIONS = Pattern.compile("^(\u200E?)[a-z0-9._]+\\1\\s|" + LABEL_MARK + ".*");

    /** For laid out text: the rule of {@link #textDirection}, for each paragraph. */
    public static final TextDirectionHeuristic PARAGRAPHS = new Paragraphs(false);

    /** The same for the feed, where an account name comes first. */
    public static final TextDirectionHeuristic FEED_PARAGRAPHS = new Paragraphs(true);

    private BidiStyle() {}

    /** The direction for a whole text. Text without an RTL paragraph is left as Instagram has it. */
    public static int textDirection(int direction, String text) {
        // Isolated text is skipped, so the preview below stays LTR.
        if (direction != LTR || !hasRtl(text)) return direction;
        String[] paragraphs = text.split("\n");
        int openings = openings(paragraphs);
        int directions = 0;
        boolean opensOtherwise = false;
        for (String paragraph : paragraphs) {
            int own = direction(paragraph, (openings & RTL) != 0);
            directions |= own;
            opensOtherwise |= own != opening(paragraph);
        }
        // LTR and RTL paragraphs together make CONTENT, which only looks at first letters.
        if (directions == CONTENT && opensOtherwise) return direction(text, true) == RTL ? RTL : CONTENT;
        return directions == 0 ? LTR : directions;
    }

    /** Isolates an RTL inbox preview, so that the dot after it stays before its time. */
    public static String inboxPreview(String preview) {
        int direction = preview == null ? LTR : textDirection(LTR, preview);
        if (direction == LTR) return preview;
        int dot = preview.endsWith(" ·") ? preview.length() - 2 : preview.length();
        return (direction == RTL ? "\u2067" : "\u2068") + preview.substring(0, dot) + "\u2069" + preview.substring(dot);
    }

    /** Gives an RTL text in a message box one direction, so that an empty or emoji line doesn't move the cursor. */
    public static void followText(TextView box) {
        int gap = Math.round(8 * box.getResources().getDisplayMetrics().density);
        box.setPaddingRelative(box.getPaddingStart(), box.getPaddingTop(), box.getPaddingEnd() + gap, box.getPaddingBottom());
        box.addTextChangedListener(new TextWatcher() {
            private int ownAlignment = View.TEXT_ALIGNMENT_TEXT_START;
            private int openings;
            private boolean insideWord;

            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                int end = start + count;
                insideWord = Math.abs(count - before) == 1 && (end > 0 && Character.isLetter(text.charAt(end - 1))
                        || count < before && end < text.length() && Character.isLetter(text.charAt(end)));
            }

            @Override
            public void afterTextChanged(Editable text) {
                // Half a word doesn't count yet, unless it is the first.
                int openingsBefore = openings;
                openings = openings(text.toString().split("\n"));
                if (insideWord && openingsBefore != 0) return;
                int direction = textDirection(LTR, text.toString());
                boolean rtl = direction != LTR;
                box.setTextDirection(direction == RTL ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_FIRST_STRONG);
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
        if (!hasRtl(caption)) return start.append(caption);

        String[] lines = caption.toString().split("(?<=\n)");
        boolean rtlText = (openings(lines) & RTL) != 0;
        int copied = 0;
        int lineStart = 0;
        for (String line : lines) {
            start.append(caption, copied, lineStart);
            copied = lineStart;
            // The layout sees one line at a time, so it needs the mark to know the others.
            if (direction(line, rtlText) == RTL) start.append(RTL_MARK);
            else if (lineStart > 0 && LIKE_ACCOUNT_NAME.matcher(line).lookingAt()) start.append(LTR_MARK);
            Matcher name = CAPTION_NAME.matcher(line);
            while (name.find()) {
                start.append(caption, copied, lineStart + name.start()).append(LTR_MARK);
                copied = lineStart + name.end();
                start.append(caption, lineStart + name.start(), copied).append(LTR_MARK);
            }
            lineStart += line.length();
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

    private static boolean hasRtl(CharSequence text) {
        return TextDirectionHeuristics.ANYRTL_LTR.isRtl(text, 0, text.length());
    }

    /**
     * Direction of a paragraph, or 0 if it has no letters. It is RTL if it opens with an RTL letter, or if most of its words
     * are RTL; Unicode lets an app look at the whole text (UAX #9, HL1), and so does Apple since iOS 26. Half of the words
     * are enough if another paragraph opens with an RTL letter.
     */
    private static int direction(CharSequence paragraph, boolean rtlText) {
        int opening = opening(paragraph);
        if (opening != LTR || !hasRtl(paragraph) || INTRO.matcher(paragraph).lookingAt()) return opening;
        int majority = 0;
        for (String word : LATIN_NAME.matcher(paragraph).replaceAll("").split("\\s+")) {
            if (word.contains("://")) continue;
            int direction = firstLetter(word);
            majority += direction == RTL ? 1 : -direction;
        }
        return majority > 0 || majority == 0 && rtlText ? RTL : LTR;
    }

    /** Which directions the paragraphs open with. */
    private static int openings(String[] paragraphs) {
        int openings = 0;
        for (String paragraph : paragraphs) openings |= opening(paragraph);
        return openings;
    }

    private static int opening(CharSequence paragraph) {
        return firstLetter(LATIN_NAME.matcher(paragraph).replaceAll(""));
    }

    /** Direction of the first letter or RTL mark, or 0. */
    private static int firstLetter(String words) {
        for (int i = 0, letter; i < words.length(); i += Character.charCount(letter)) {
            letter = words.codePointAt(i);
            if (letter == RTL_MARK) return RTL;
            if (!Character.isLetter(letter)) continue;
            switch (Character.getDirectionality(letter)) {
                case Character.DIRECTIONALITY_LEFT_TO_RIGHT:
                    return LTR;
                case Character.DIRECTIONALITY_RIGHT_TO_LEFT:
                case Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC:
                    return RTL;
            }
        }
        return 0;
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
            String paragraph = text.subSequence(start, start + count).toString();
            String words = paragraph;
            if (feed) {
                paragraph = paragraph.replace(RTL_MARK + "…", LABEL_MARK + "…");
                words = FEED_ADDITIONS.matcher(paragraph).replaceAll("");
            }
            return direction(words, false) == RTL || TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(paragraph, 0, count);
        }
    }
}
