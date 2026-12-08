package com.example.shader

import android.content.Context
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.model.AnimeFilterConfig

@UnstableApi
class AnimeAbstractionEffect(
    private val config: AnimeFilterConfig,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AnimeAbstractionShaderProgram(useHdr = useHdr, config = config)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

@UnstableApi
class AnimeCelInkEffect(
    private val config: AnimeFilterConfig,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AnimeCelInkShaderProgram(useHdr = useHdr, config = config)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

@UnstableApi
object AnimeGlEffects {
    fun create(config: AnimeFilterConfig): List<Effect> = listOf(
        AnimeAbstractionEffect(config),
        AnimeCelInkEffect(config),
    )
}
