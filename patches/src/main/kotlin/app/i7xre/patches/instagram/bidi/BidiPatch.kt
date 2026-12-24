/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.i7xre.patches.instagram.bidi

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.InstructionLocation.MatchAfterImmediately
import app.morphe.patcher.InstructionLocation.MatchAfterWithin
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.fieldAccess
import app.morphe.patcher.methodCall
import app.morphe.patcher.opcode
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.string
import app.morphe.patcher.util.getReference
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val HELPER = "Lapp/i7xre/extension/bidi/BidiStyle;"
private const val HEURISTIC = "Landroid/text/TextDirectionHeuristic;"
private const val LAYOUT_BUILDER = "Landroid/text/StaticLayout\$Builder;"
private const val STRING = "Ljava/lang/String;"
private val ARGUMENT_MOVES = setOf(
    Opcode.MOVE, Opcode.MOVE_FROM16, Opcode.MOVE_OBJECT, Opcode.MOVE_OBJECT_FROM16,
)

/** Compose's AndroidParagraphIntrinsics constructor, which every Compose text goes through. */
private object ParagraphIntrinsicsFingerprint : Fingerprint(
    name = "<init>",
    returnType = "V",
    parameters = listOf("L", "L", "L", "Ljava/lang/String;", "Ljava/util/List;", "Ljava/util/List;"),
    filters = listOf(string("Invalid TextDirection.")),
)

/** Draws the hint and the text of the message box. Absent where the box is still a platform EditText. */
private object ComposeMessageBoxFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        // Modifier.padding(horizontal, vertical)
        methodCall(parameters = listOf("L", "F", "F"), returnType = "L"),
        methodCall(
            definingClass = "Landroidx/compose/foundation/layout/BoxKt;",
            parameters = listOf("Landroidx/compose/ui/Alignment;", "Z"),
        ),
        string("composer.editor.hint"),
    ),
)

/** Draws the hint and the text of the comment box where it is not a platform EditText, as in 461. */
private object ComposeCommentBoxFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    filters = listOf(
        // Modifier.fillMaxWidth()
        fieldAccess(opcode = Opcode.SGET_OBJECT),
        fieldAccess(
            opcode = Opcode.SGET_OBJECT,
            type = "Landroidx/compose/ui/Alignment;",
            location = MatchAfterImmediately(),
        ),
        methodCall(
            definingClass = "Landroidx/compose/foundation/layout/BoxKt;",
            parameters = listOf("Landroidx/compose/ui/Alignment;", "Z"),
        ),
        string("hintTextAnimation"),
    ),
)

/** The platform EditText that is the message box in some chats and versions, and the comment box. */
private object MessageBoxFingerprint : Fingerprint(
    definingClass = "Lcom/instagram/ui/widget/textview/ComposerAutoCompleteTextView;",
    name = "<init>",
    parameters = listOf("Landroid/content/Context;", "Landroid/util/AttributeSet;"),
    filters = listOf(opcode(Opcode.RETURN_VOID)),
)

/** Rows of the inbox. The preview may already end with the dot that separates it from its time. */
private object InboxPreviewFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Ljava/lang/String;"),
        fieldAccess(opcode = Opcode.IGET, type = "I", location = MatchAfterImmediately()),
        opcode(Opcode.INT_TO_LONG, MatchAfterImmediately()),
        string("·", location = MatchAfterWithin(15)),
        string("__THREAD_ROW_DIGEST_BOUNDARY__"),
    ),
)

/** Lays out captions and comment previews in the feed. */
private object FeedLayoutFingerprint : Fingerprint(
    returnType = "Landroid/text/StaticLayout;",
    parameters = listOf("Ljava/lang/CharSequence;"),
    filters = listOf(
        methodCall(definingClass = LAYOUT_BUILDER, name = "build"),
        string("InvalidTextLayoutCreation"),
    ),
)

private const val APPEND = "append"
private const val RTL_MARK = "\u200F"
private const val LTR_MARK = "\u200E"
private const val SPANNABLE_BUILDER = "Landroid/text/SpannableStringBuilder;"

/**
 * Puts the account name before the caption. In an RTL interface, Instagram starts the caption with an RTL mark.
 * The builder then gets that mark, a title, a line break and the caption.
 */
private object FullCaptionFingerprint : Fingerprint(
    returnType = SPANNABLE_BUILDER,
    filters = listOf(
        string(RTL_MARK),
        methodCall(definingClass = SPANNABLE_BUILDER, name = APPEND, location = MatchAfterImmediately()),
        methodCall(definingClass = SPANNABLE_BUILDER, name = APPEND),
        string("\n", location = MatchAfterImmediately()),
        methodCall(definingClass = SPANNABLE_BUILDER, name = APPEND, location = MatchAfterImmediately()),
        methodCall(definingClass = SPANNABLE_BUILDER, name = APPEND, location = MatchAfterImmediately()),
    ),
)

/** The same for a caption that is cut with "more": the builder is created with the mark. */
private object CutCaptionFingerprint : Fingerprint(
    returnType = SPANNABLE_BUILDER,
    filters = listOf(
        string(RTL_MARK),
        methodCall(
            definingClass = SPANNABLE_BUILDER,
            name = "<init>",
            parameters = listOf("Ljava/lang/CharSequence;"),
            location = MatchAfterWithin(1),
        ),
        string("", location = MatchAfterWithin(1)),
        methodCall(definingClass = SPANNABLE_BUILDER, name = APPEND),
    ),
)

/** Writes the account name that opens a caption: a mark, the name and a space. */
private object CaptionAccountFingerprint : Fingerprint(
    returnType = SPANNABLE_BUILDER,
    parameters = listOf("Landroid/content/Context;", "L", "Lkotlin/jvm/functions/Function0;"),
    filters = listOf(
        string(""),
        string(RTL_MARK),
        methodCall(definingClass = SPANNABLE_BUILDER, name = APPEND),
        string(" "),
        methodCall(definingClass = SPANNABLE_BUILDER, name = APPEND, location = MatchAfterImmediately()),
    ),
)

/** Facebook's TextLayoutBuilder, which lays out Litho text. */
private object LithoLayoutFingerprint : Fingerprint(
    returnType = "Landroid/text/Layout;",
    parameters = listOf(),
    filters = listOf(string("TextLayoutBuilder")),
)

/** Captions are laid out once more, by the plain constructor and with the feed's own paint. */
private class FeedConstructorFingerprint(feedLayout: String) : Fingerprint(
    filters = listOf(
        fieldAccess(definingClass = feedLayout, type = "Landroid/text/TextPaint;"),
        methodCall(
            definingClass = "Landroid/text/StaticLayout;",
            name = "<init>",
            parameters = FEED_CONSTRUCTOR_PARAMETERS,
        ),
    ),
)

private val FEED_CONSTRUCTOR_PARAMETERS = listOf(
    "Ljava/lang/CharSequence;", "Landroid/text/TextPaint;", "I", "Landroid/text/Layout\$Alignment;", "F", "F", "Z",
)

private const val NOTIFICATION = "Landroid/app/Notification\$"
private const val CHAR_SEQUENCE = "Ljava/lang/CharSequence;"

/**
 * Where AndroidX hands the text of a notification to Android: the text itself, its expanded form, its lines
 * and its messages. AndroidX stores a message twice, so that one is changed when it is created.
 */
private val notificationTextFingerprints = listOf(
    Fingerprint(
        name = "<init>",
        filters = listOf(
            methodCall(definingClass = "${NOTIFICATION}Builder;", name = "setTicker", parameters = listOf(CHAR_SEQUENCE, "Landroid/widget/RemoteViews;")),
            methodCall(definingClass = "${NOTIFICATION}Builder;", name = "setContentText"),
        ),
    ),
    Fingerprint(
        definingClass = "Landroidx/core/app/NotificationCompat\$BigTextStyle;",
        filters = listOf(methodCall(definingClass = "${NOTIFICATION}BigTextStyle;", name = "bigText")),
    ),
    Fingerprint(
        definingClass = "Landroidx/core/app/NotificationCompat\$InboxStyle;",
        filters = listOf(methodCall(definingClass = "${NOTIFICATION}InboxStyle;", name = "addLine")),
    ),
    Fingerprint(
        name = "<init>",
        returnType = "V",
        parameters = listOf("L", CHAR_SEQUENCE, "J"),
        filters = listOf(
            fieldAccess(opcode = Opcode.IPUT_OBJECT, type = "Landroid/os/Bundle;"),
            fieldAccess(opcode = Opcode.IPUT_OBJECT, type = CHAR_SEQUENCE, location = MatchAfterImmediately()),
        ),
    ),
)

@Suppress("unused")
val bidiPatch = bytecodePatch(
    name = "Fix bidirectional text",
    description = "Lays out right-to-left text in its own direction when the app language is left-to-right.",
    default = true,
) {
    compatibleWith(
        Compatibility(
            name = "Instagram",
            packageName = "com.instagram.android",
            apkFileType = ApkFileType.APKM,
            appIconColor = 0xFC483C,
            targets = listOf("458.0.0.58.163", "456.0.0.53.78", "461.0.0.0.0")
                .map { AppTarget(version = it, minSdk = 28) },
        ),
    )
    extendWith("extensions/bidi.mpe")

    execute {
        val textStyle = ParagraphIntrinsicsFingerprint.method.parameterTypes.first().toString()
        ParagraphIntrinsicsFingerprint.method.apply {
            // textStyle.paragraphStyle.textDirection
            val directionIndex = instructions.zipWithNext().indexOfFirst { (paragraphStyle, direction) ->
                paragraphStyle.opcode == Opcode.IGET_OBJECT && direction.opcode == Opcode.IGET &&
                    paragraphStyle.getReference<FieldReference>()?.definingClass == textStyle
            } + 1
            if (directionIndex !in 1 until ParagraphIntrinsicsFingerprint.instructionMatches.first().index) {
                throw PatchException("Paragraph direction not found")
            }
            val direction = getInstruction<TwoRegisterInstruction>(directionIndex).registerA
            val text = implementation!!.registerCount - 3

            addInstructions(
                directionIndex + 1,
                """
                    move/from16 t0, v$direction
                    move-object/from16 t1, v$text
                    invoke-static { t0, t1 }, $HELPER->textDirection(ILjava/lang/String;)I
                    move-result v$direction
                """,
            )
        }

        MessageBoxFingerprint.method.addInstructions(
            MessageBoxFingerprint.instructionMatches.last().index,
            "invoke-static/range { p0 .. p0 }, $HELPER->followText(Landroid/widget/TextView;)V",
        )

        FeedLayoutFingerprint.method.apply {
            val build = FeedLayoutFingerprint.instructionMatches.first().index
            val builder = getInstruction<FiveRegisterInstruction>(build).registerC
            addInstructions(
                build,
                """
                    sget-object t0, $HELPER->FEED_PARAGRAPHS:$HEURISTIC
                    invoke-virtual { v$builder, t0 }, $LAYOUT_BUILDER->setTextDirection($HEURISTIC)$LAYOUT_BUILDER
                """,
            )
        }

        FeedConstructorFingerprint(FeedLayoutFingerprint.classDef.type).matchAll().forEach { match ->
            val index = match.instructionMatches.last().index
            val layout = match.method.getInstruction<RegisterRangeInstruction>(index).startRegister
            match.method.replaceInstruction(
                index,
                "invoke-static/range { v${layout + 1} .. v${layout + 7} }, " +
                    "$HELPER->feedLayout(${FEED_CONSTRUCTOR_PARAMETERS.joinToString("")})Landroid/text/StaticLayout;",
            )
            match.method.addInstructions(index + 1, "move-result-object v$layout")
        }

        listOf(FullCaptionFingerprint, CutCaptionFingerprint).forEach { fingerprint ->
            fingerprint.matchOrNull()?.let { match ->
                val index = match.instructionMatches.last().index
                val append = match.method.getInstruction<FiveRegisterInstruction>(index)
                match.method.replaceInstruction(
                    index,
                    "invoke-static { v${append.registerC}, v${append.registerD} }, " +
                        "$HELPER->appendCaption(${SPANNABLE_BUILDER}Ljava/lang/CharSequence;)$SPANNABLE_BUILDER",
                )
            }
        }

        // An underscore at either end of the name would go to its other side in an RTL caption.
        CaptionAccountFingerprint.matchOrNull()?.let { match ->
            listOf(0 to LTR_MARK, 3 to "$LTR_MARK ").forEach { (string, text) ->
                val index = match.instructionMatches[string].index
                val register = match.method.getInstruction<OneRegisterInstruction>(index).registerA
                match.method.replaceInstruction(index, "const-string v$register, \"$text\"")
            }
        }

        // "… more" starts with an RTL mark only in an RTL interface. The mark changes nothing in an LTR caption.
        FullCaptionFingerprint.matchOrNull()?.classDef?.let { caption ->
            fun Instruction.isMark() = getReference<StringReference>()?.string == RTL_MARK
            // 456 and 458 add the mark in a method of its own, and also check the interface before they call it.
            val markMethod = caption.methods.firstOrNull { method ->
                method.returnType == STRING && method.parameterTypes.map { it.toString() } == listOf(STRING, "Z") &&
                    method.implementation?.instructions?.any { it.isMark() } == true
            }?.name
            fun Instruction.callsMark() = getReference<MethodReference>()?.let {
                it.definingClass == caption.type && it.name == markMethod && it.returnType == STRING
            } == true

            caption.methods.filter { it.implementation != null }.forEach { method ->
                val code = method.instructions.toList()
                code.indices.filter { code[it].isMark() || code[it].callsMark() }.forEach { mark ->
                    var check = mark - 1
                    while (check >= 0 && code[check].opcode in ARGUMENT_MOVES) check--
                    if (check >= 0 && code[check].opcode == Opcode.IF_EQZ) method.replaceInstruction(check, "nop")
                }
            }
        }

        LithoLayoutFingerprint.method.apply {
            val firstStrong = instructions.indices.filter {
                getInstruction(it).getReference<FieldReference>()?.name == "FIRSTSTRONG_LTR"
            }
            if (firstStrong.isEmpty()) throw PatchException("Litho text direction not found")
            firstStrong.forEach {
                val register = getInstruction<OneRegisterInstruction>(it).registerA
                replaceInstruction(it, "sget-object v$register, $HELPER->PARAGRAPHS:$HEURISTIC")
            }
        }

        InboxPreviewFingerprint.matchAllOrNull()?.forEach { match ->
            val index = match.instructionMatches.first().index
            val preview = match.method.getInstruction<TwoRegisterInstruction>(index).registerA
            match.method.addInstructions(
                index + 1,
                """
                    invoke-static/range { v$preview .. v$preview }, $HELPER->inboxPreview(Ljava/lang/String;)Ljava/lang/String;
                    move-result-object v$preview
                """,
            )
        }

        // These only change how a notification reads, so a missing one doesn't stop the patch.
        notificationTextFingerprints.forEach { fingerprint ->
            fingerprint.matchOrNull()?.let { match ->
                val index = match.instructionMatches.last().index
                val text = when (val instruction = match.method.getInstruction(index)) {
                    is FiveRegisterInstruction -> instruction.registerD
                    else -> (instruction as TwoRegisterInstruction).registerA
                }
                match.method.addInstructions(
                    index,
                    """
                        invoke-static/range { v$text .. v$text }, $HELPER->notificationText($CHAR_SEQUENCE)$CHAR_SEQUENCE
                        move-result-object v$text
                    """,
                )
            }
        }

        // The text is narrower than its box, so RTL text would start in the middle of it.
        listOf(ComposeMessageBoxFingerprint to 1, ComposeCommentBoxFingerprint to 2).forEach { (fingerprint, boxCall) ->
            fingerprint.matchOrNull()?.let { box ->
                box.method.apply {
                    val index = box.instructionMatches[boxCall].index
                    val alignment = getInstruction<FiveRegisterInstruction>(index).registerC
                    val measurePolicy = getInstruction<OneRegisterInstruction>(index + 1).registerA
                    addInstructions(
                        index + 2,
                        """
                            const/4 t0, 0x1    # propagateMinConstraints
                            invoke-static { v$alignment, t0 }, ${getInstruction(index).getReference<MethodReference>()}
                            move-result-object v$measurePolicy
                        """,
                    )
                }
            }
        }

        // The comment box also has a minimum height, so its text would move up. Adds wrapContentHeight() to its modifier.
        ComposeCommentBoxFingerprint.matchOrNull()?.let { box ->
            val index = box.instructionMatches.first().index
            val modifier = box.method.getInstruction<OneRegisterInstruction>(index).registerA
            val sizes = classDefBy(box.method.getInstruction(index).getReference<FieldReference>()!!.definingClass)
            // Compose's constants: three that fill, two that wrap the width, and then the one that centers the height.
            val wrapHeight = sizes.methods.first { it.name == "<clinit>" }.implementation!!.instructions
                .filter { it.opcode == Opcode.SPUT_OBJECT }[5].getReference<FieldReference>()
            val then = sizes.methods.firstNotNullOf { method ->
                method.implementation?.instructions?.firstNotNullOfOrNull { instruction ->
                    instruction.getReference<MethodReference>()?.takeIf {
                        instruction.opcode == Opcode.INVOKE_INTERFACE && it.returnType == it.definingClass &&
                            it.parameterTypes.map { type -> type.toString() } == listOf(it.definingClass)
                    }
                }
            }
            box.method.addInstructions(
                index + 1,
                """
                    sget-object t0, $wrapHeight
                    invoke-interface { v$modifier, t0 }, $then
                    move-result-object v$modifier
                """,
            )
        }

        // Keeps the text off the send button.
        ComposeMessageBoxFingerprint.matchOrNull()?.let { box ->
            val padding = box.instructionMatches.first().index
            val register = box.method.getInstruction<FiveRegisterInstruction>(padding).registerD
            box.method.addInstructions(padding, "const/high16 v$register, 0x41000000    # 8.0f")
        }
    }
}
