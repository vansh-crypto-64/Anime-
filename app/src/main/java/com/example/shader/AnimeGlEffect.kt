package com.example.shader

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.model.AnimeFilterConfig

@UnstableApi
class AnimeGlEffect(
    private val config: AnimeFilterConfig,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AnimeShaderProgram(useHdr = useHdr, config = config)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}
