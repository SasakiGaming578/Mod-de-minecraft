package com.ejemplo.elementos;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Slime;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Elementos.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    static ResourceLocation tex(String name) { return new ResourceLocation(Elementos.ID, "textures/entity/" + name + ".png"); }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Elementos.COMPANION.get(), CompanionRenderer::new);
        Elementos.SLIMES.forEach((element, type) -> event.registerEntityRenderer(type.get(), ctx -> new SlimeRenderer(ctx) {
            @Override public ResourceLocation getTextureLocation(Slime s) { return tex("slime_" + element.id()); }
        }));
    }

    static class CompanionRenderer extends HumanoidMobRenderer<Companion, HumanoidModel<Companion>> {
        CompanionRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.5f);
            addLayer(new Genes(this));
        }
        @Override public ResourceLocation getTextureLocation(Companion c) { return tex("vacio"); }
        @Override protected void scale(Companion c, PoseStack pose, float partial) {
            float s = c.height();
            pose.scale(s, s, s);
        }
    }

    /** Pinta piel, ropa, ojos y pelo con los colores de los genes. */
    static class Genes extends RenderLayer<Companion, HumanoidModel<Companion>> {
        Genes(CompanionRenderer parent) { super(parent); }

        private void paint(String name, int rgb, PoseStack pose, MultiBufferSource buf, int light, Companion c) {
            renderColoredCutoutModel(getParentModel(), tex(name), pose, buf, light, c,
                    ((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, Companion c, float a, float b,
                           float partial, float age, float yaw, float pitch) {
            if (c.isInvisible()) return;
            paint("piel", c.skin(), pose, buf, light, c);
            paint("ropa", c.element().color, pose, buf, light, c);
            paint("ojos", c.eyes(), pose, buf, light, c);
            paint(c.female() ? "pelo_largo" : "pelo_corto", c.hair(), pose, buf, light, c);
        }
    }
}
