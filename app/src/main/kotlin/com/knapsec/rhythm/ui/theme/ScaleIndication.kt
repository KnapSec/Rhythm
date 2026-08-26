package com.knapsec.rhythm.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import kotlinx.coroutines.launch

/**
 * Replaces Material's stock ripple app-wide, wired in once via `LocalIndication` in
 * [RhythmTheme].
 *
 * A generic ripple is the single most recognisable "default Compose app" tell (DESIGN.md
 * §3). This scales the pressed element toward the exact point touched rather than
 * uniformly toward its centre, so tapping a card's corner reads as pressing that corner,
 * not the whole card flexing from its middle.
 */
object ScaleIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        ScaleIndicationNode(interactionSource)

    override fun equals(other: Any?) = other === this

    override fun hashCode() = System.identityHashCode(this)
}

private class ScaleIndicationNode(
    private val interactionSource: InteractionSource,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {

    private val scale = Animatable(1f)
    private var pivot: Offset = Offset.Unspecified

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                // Read fresh per interaction, not cached at attach — a node can outlive
                // several presses, and toggling the setting mid-session (DESIGN.md §7's
                // "never skip this") should take effect on the very next tap, not wait for
                // recomposition.
                val reduceMotion = currentValueOf(LocalReduceMotion)
                when (interaction) {
                    is PressInteraction.Press -> {
                        pivot = interaction.pressPosition
                        if (reduceMotion) {
                            scale.snapTo(PRESSED_SCALE)
                        } else {
                            scale.animateTo(
                                targetValue = PRESSED_SCALE,
                                animationSpec = spring(dampingRatio = PRESS_DAMPING, stiffness = PRESS_STIFFNESS),
                            )
                        }
                    }

                    is PressInteraction.Release, is PressInteraction.Cancel ->
                        if (reduceMotion) {
                            scale.snapTo(1f)
                        } else {
                            scale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = RELEASE_DAMPING, stiffness = RELEASE_STIFFNESS),
                            )
                        }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val origin = if (pivot.isSpecified) pivot else center
        scale(scale.value, pivot = origin) {
            this@draw.drawContent()
        }
    }

    private companion object {
        const val PRESSED_SCALE = 0.97f
        const val PRESS_DAMPING = 0.6f
        const val PRESS_STIFFNESS = 800f
        const val RELEASE_DAMPING = 0.5f
        const val RELEASE_STIFFNESS = 380f
    }
}
