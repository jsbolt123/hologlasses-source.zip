package dev.hologlasses;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.dimaskama.mcef.api.MCEFBrowser;
import net.minecraft.client.renderer.texture.AbstractTexture;

/** Lets Minecraft draw MCEF's texture. MCEF owns it, so we never close it. */
public final class BrowserTexture extends AbstractTexture {
    private final MCEFBrowser browser;

    public BrowserTexture(MCEFBrowser browser) {
        this.browser = browser;
    }

    @Override
    public GpuTexture getTexture() {
        return browser.getTexture();
    }

    @Override
    public GpuTextureView getTextureView() {
        return browser.getTextureView();
    }

    @Override
    public GpuSampler getSampler() {
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }

    @Override
    public void close() {
    }
}
