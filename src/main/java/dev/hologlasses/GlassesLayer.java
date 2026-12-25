package dev.hologlasses;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Draws the glasses on your own head out of tiny concrete boxes. */
public class GlassesLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final Block[] FRAMES = {Blocks.BLACK_CONCRETE, Blocks.BROWN_CONCRETE, Blocks.BLUE_CONCRETE,
            Blocks.WHITE_CONCRETE, Blocks.RED_CONCRETE, Blocks.PINK_CONCRETE};
    public static final int[] FRAME_SWATCH = {0xFF101014, 0xFF6B4226, 0xFF2C3E9E, 0xFFEDEDED, 0xFFC0262C, 0xFFE87BA4};

    public GlassesLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
        Minecraft mc = Minecraft.getInstance();
        if (!HoloGlasses.config.glassesOn || state.isInvisible || mc.player == null || state.id != mc.player.getId()) return;

        BlockState frame = FRAMES[Math.floorMod(HoloGlasses.config.frames, FRAMES.length)].defaultBlockState();
        BlockState lens = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();

        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        // units are pixels of the player model (1/16 block); front of the head is -z
        for (int side = -1; side <= 1; side += 2) {
            float x = side < 0 ? -3.75F : 0.75F;
            box(pose, nodes, light, frame, x, -5.0F, -4.75F, 3.0F, 0.6F, 0.6F);
            box(pose, nodes, light, frame, x, -3.0F, -4.75F, 3.0F, 0.6F, 0.6F);
            box(pose, nodes, light, frame, x, -4.4F, -4.75F, 0.6F, 1.4F, 0.6F);
            box(pose, nodes, light, frame, x + 2.4F, -4.4F, -4.75F, 0.6F, 1.4F, 0.6F);
            box(pose, nodes, light, lens, x + 0.6F, -4.4F, -4.55F, 1.8F, 1.4F, 0.2F);
            // arms along the sides of the head
            box(pose, nodes, light, frame, side < 0 ? -4.75F : 4.15F, -4.6F, -4.75F, 0.6F, 0.6F, 5.5F);
        }
        box(pose, nodes, light, frame, -0.75F, -4.6F, -4.75F, 1.5F, 0.6F, 0.6F);
        box(pose, nodes, light, frame, -4.75F, -4.6F, -4.75F, 1.0F, 0.6F, 0.6F);
        box(pose, nodes, light, frame, 3.75F, -4.6F, -4.75F, 1.0F, 0.6F, 0.6F);
        pose.popPose();
    }

    private static void box(PoseStack pose, SubmitNodeCollector nodes, int light, BlockState state,
                            float x, float y, float z, float w, float h, float d) {
        pose.pushPose();
        pose.translate(x / 16F, y / 16F, z / 16F);
        pose.scale(w / 16F, h / 16F, d / 16F);
        nodes.order(0).submitBlock(pose, state, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
