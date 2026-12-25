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

    private static final char RTL_MARK = '\u200F';
    private static final char LTR_MARK = '\u200E';

    /** Mentions and hashtags in Latin letters. A reply opens with one in any language, so they don't set the direction. */
    private static final Pattern OPENING_NAME = Pattern.compile("[@#][\\p{script=Latin}\\p{N}_.]+");

    /**
     * Where a caption needs marks: around these names, and before a later line that opens with a Latin word, which would
     * pass for the account name. Android 9 rejects \p{IsLatin}.
     */
    private static final Pattern CAPTION_MARKS = Pattern.compile("(?<![A-Za-z0-9_.+-])[@#][A-Za-z_](?:[A-Za-z0-9_.]*[A-Za-z0-9_])?"
            + "|(?<=\n)(?=[0-9._]*[a-z][a-z0-9._]*\\s)");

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

    /**
     * Each paragraph follows its first letter, as Android and Unicode do by default. Text without a paragraph that opens
     * with an RTL letter is left as Instagram has it.
     */
    public static int textDirection(int direction, String text) {
        // Isolated text is skipped, so the preview below stays LTR.
        if (direction != LTR || !TextDirectionHeuristics.ANYRTL_LTR.isRtl(text, 0, text.length())) return direction;
        int directions = 0;
        for (String paragraph : text.split("\n")) directions |= opening(paragraph);
        // LTR and RTL paragraphs together make CONTENT.
        return directions == 0 ? LTR : directions;
    }

    /** Isolates an inbox preview that opens with an RTL letter, so that the dot after it stays before its time. */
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

            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable text) {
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
        if (!TextDirectionHeuristics.ANYRTL_LTR.isRtl(caption, 0, caption.length())) return start.append(caption);

        int lineEnd = TextUtils.indexOf(caption, '\n');
        if (PARAGRAPHS.isRtl(caption, 0, lineEnd < 0 ? caption.length() : lineEnd)) start.append(RTL_MARK);
        int copied = 0;
        Matcher name = CAPTION_MARKS.matcher(caption);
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

    /** Direction of the first letter, or 0. */
    private static int opening(CharSequence text) {
        String words = OPENING_NAME.matcher(text).replaceAll("");
        for (int i = 0, letter; i < words.length(); i += Character.charCount(letter)) {
            letter = words.codePointAt(i);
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
            return opening(words) == RTL || TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(paragraph, 0, count);
        }
    }
}
