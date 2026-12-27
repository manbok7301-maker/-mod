package kr.cheongryong;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class Client {
    static ResourceLocation id(String path) { return new ResourceLocation("cheongryong", path); }

    static class Model extends GeoModel<DragonBoss> {
        public ResourceLocation getModelResource(DragonBoss e) { return id("geo/dragon.geo.json"); }
        public ResourceLocation getTextureResource(DragonBoss e) { return id("textures/entity/dragon.png"); }
        public ResourceLocation getAnimationResource(DragonBoss e) { return id("animations/dragon.animation.json"); }
    }
    static class Renderer extends GeoEntityRenderer<DragonBoss> {
        Renderer(EntityRendererProvider.Context c) { super(c, new Model()); shadowRadius = 3f; }
    }

    @Mod.EventBusSubscriber(modid = "cheongryong", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Setup {
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(Cheongryong.DRAGON.get(), Renderer::new);
        }
    }

    @Mod.EventBusSubscriber(modid = "cheongryong", value = Dist.CLIENT)
    public static class Hud {
        @SubscribeEvent public static void bar(CustomizeGuiOverlayEvent.BossEventProgress e) {
            if (!(e.getBossEvent().getName().getContents() instanceof TranslatableContents t)
                    || !t.getKey().equals("entity.cheongryong.dragon")) return;
            e.setCanceled(true);
            float p = e.getBossEvent().getProgress();
            GuiGraphics g = e.getGuiGraphics();
            g.pose().pushPose();
            g.pose().translate(g.guiWidth() / 2f - 128, e.getY() - 8, 0);
            g.pose().scale(0.5f, 0.5f, 1);
            g.blit(id("textures/gui/bar.png"), 0, 0, 0, 0, 512, 75, 512, 75);
            g.blit(id("textures/gui/fill.png"), 36, 34, 0, 0, (int) (440 * p), 14, 440, 14);
            g.pose().popPose();
            g.drawCenteredString(net.minecraft.client.Minecraft.getInstance().font,
                (int) Math.ceil(400 * p) + " / 400", g.guiWidth() / 2, e.getY() + 21, 0xFFFFFF);
            e.setIncrement(40);
        }
    }
}
