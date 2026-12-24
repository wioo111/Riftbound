package dev.riftstrata.world.wildlife;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animation.AnimationState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid = "riftstrata", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WildCreatureRenderers {
    private WildCreatureRenderers() {}

    @SubscribeEvent public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        LongNightCreatures.ALL.forEach((id, ref) ->
                event.registerEntityRenderer(ref.get(), ctx -> new Renderer<>(ctx, id, .34F)));
        event.registerEntityRenderer(WildCreatures.SILENT_MINER.get(), SilentMinerRenderer::new);
        event.registerEntityRenderer(WildCreatures.BELL_KEEPER.get(), ctx -> new Renderer<>(ctx, "bell_keeper", 0.35F));
        event.registerEntityRenderer(WildCreatures.IRON_MASK_PRISONER.get(), ctx -> new Renderer<>(ctx, "iron_mask_prisoner", 0.35F));
        event.registerEntityRenderer(WildCreatures.ASH_FEATHER_HUNTER.get(), ctx -> new Renderer<>(ctx, "ash_feather_hunter", 0.33F));
        event.registerEntityRenderer(WildCreatures.ACID_BEETLE.get(), ctx -> new Renderer<>(ctx, "acid_beetle", 0.43F));
        event.registerEntityRenderer(WildCreatures.STELE_BEARER.get(), ctx -> new Renderer<>(ctx, "stele_bearer", 0.47F));
        event.registerEntityRenderer(WildCreatures.LAMPLESS_WATCHMAN.get(), ctx -> new Renderer<>(ctx, "lampless_watchman", 0.30F));
        event.registerEntityRenderer(WildCreatures.BONE_STITCHER.get(), ctx -> new Renderer<>(ctx, "bone_stitcher", 0.42F));
        event.registerEntityRenderer(WildCreatures.RED_CLAD_GHOST.get(), ctx -> new Renderer<>(ctx, "red_clad_ghost", 0.31F));
        event.registerEntityRenderer(WildCreatures.CORPSE_DOG.get(), ctx -> new Renderer<>(ctx, "corpse_dog", 0.41F));
    }

    private static final class Renderer<T extends WildMonster> extends GeoEntityRenderer<T> {
        private final boolean spectral;
        Renderer(EntityRendererProvider.Context context, String id, float shadow) {
            super(context, new Model<>(id));
            spectral = "wraith".equals(id);
            shadowRadius = shadow;
        }
        @Override public RenderType getRenderType(T mob, ResourceLocation texture,
                                                   MultiBufferSource buffers, float partialTick) {
            // Preserve true per-texel alpha on the trailing wraith ribbon only.
            return spectral ? RenderType.entityTranslucent(texture)
                    : super.getRenderType(mob, texture, buffers, partialTick);
        }
        @Override public void render(T mob, float yaw, float partial, com.mojang.blaze3d.vertex.PoseStack pose,
                                      MultiBufferSource buffers, int light) {
            HuntTraceRenderer.render(mob,pose,buffers,partial);
            if (mob instanceof RedCladGhost ghost) RedGhostTrace.render(ghost, pose, buffers, partial);
            if (mob instanceof LongNightBeast.Hag hag) NightHagTrace.render(hag, pose, buffers, partial);
            super.render(mob, yaw, partial, pose, buffers, light);
        }
        @Override protected float getDeathMaxRotation(T mob) { return 0; }
        @Override public boolean shouldRender(T mob, net.minecraft.client.renderer.culling.Frustum frustum,
                                              double x, double y, double z) {
            if (super.shouldRender(mob, frustum, x, y, z)) return true;
            if(mob.shouldRender(x,y,z) && HuntTraceRenderer.visible(mob,frustum))return true;
            if (mob instanceof RedCladGhost ghost && mob.shouldRender(x,y,z)
                    && ghost.clothTrace().filter(p -> ghost.level().hasChunkAt(p))
                            .map(p -> frustum.isVisible(new net.minecraft.world.phys.AABB(p).inflate(.6))).orElse(false)) return true;
            if (mob instanceof LongNightBeast.Hag hag && mob.shouldRender(x,y,z)
                    && hag.immersionBasket().filter(p -> hag.level().hasChunkAt(p))
                        .map(p -> frustum.isVisible(new net.minecraft.world.phys.AABB(p).inflate(.6))).orElse(false)) return true;
            // Fallen articulated creatures can extend outside their upright hitboxes.
            // Preserve ordinary distance and live-entity culling.
            return mob.isDeadOrDying() && mob.shouldRender(x, y, z)
                    && frustum.isVisible(mob.getBoundingBoxForCulling().inflate(2.5, 1.0, 2.5));
        }

    }

    private static final class Model<T extends WildMonster> extends GeoModel<T> {
        private final ResourceLocation model, texture, animation;
        Model(String id) {
            model = new ResourceLocation("riftstrata", "geo/" + id + ".geo.json");
            texture = new ResourceLocation("riftstrata", "textures/entity/" + id + ".png");
            animation = new ResourceLocation("riftstrata", "animations/" + id + ".animation.json");
        }
        @Override public void setCustomAnimations(T mob, long instance, AnimationState<T> state) {
            super.setCustomAnimations(mob, instance, state);
            if (mob instanceof LongNightBeast.Drowner drowner && !state.isMoving()
                    && !drowner.isDeadOrDying() && !state.getController().isPlayingTriggeredAnimation()
                    && DrownerImmersion.waterSurface(drowner)) {
                // The authored peek animation resets the root track every frame.
                // This is a client-only visual correction to the actual local water height.
                getBone("root").ifPresent(root -> root.setPosY(DrownerImmersion.peekOffset(drowner)));
            }
            if (mob instanceof LongNightBeast.Wendigo) {
                long seed=mob.getUUID().getLeastSignificantBits();
                getBone("antler_variant").ifPresent(bone -> bone.setHidden((seed & 1L) != 0));
                getBone("antler_left_tip").ifPresent(bone -> bone.setHidden((seed & 2L) != 0));
            }
            if (mob instanceof LongNightBeast.Wraith ghost) {
                float lag = WraithMotionVisual.lag(ghost);
                for (int i=0;i<5;i++) {
                    final float add=lag*(i+1)/5;
                    getBone("vapour_"+i).ifPresent(bone -> bone.setRotY(bone.getRotY()+add));
                }
            }
            if (mob instanceof SteleBearer)
                getBone("chipped_corner").ifPresent(bone->bone.setHidden((mob.getUUID().getLeastSignificantBits()&2L)!=0));
            if (mob instanceof LongNightBeast.Coffin) {
                long id=mob.getUUID().getLeastSignificantBits();
                getBone("seal_tip").ifPresent(bone -> bone.setHidden((id&2L)!=0));
                getBone("lid_chip").ifPresent(bone -> bone.setHidden((id&4L)!=0));
            }
            if (mob instanceof LongNightBeast.Werewolf) {
                long id=mob.getUUID().getLeastSignificantBits();
                getBone("ear_tip").ifPresent(bone -> bone.setHidden((id & 2L)!=0));
                getBone("rag_r").ifPresent(bone -> bone.setHidden((id & 4L)!=0));
            }
            if (mob instanceof SilentMiner miner && !miner.digging() && !mob.isDeadOrDying()) {
                getBone("head").ifPresent(head -> {
                    head.setRotY(Mth.clamp(Mth.wrapDegrees(mob.yHeadRot - mob.yBodyRot), -70, 70) * Mth.DEG_TO_RAD);
                    head.setRotX(Mth.clamp(mob.getXRot(), -40, 40) * Mth.DEG_TO_RAD);
                });
            }
        }
        @Override public ResourceLocation getModelResource(T mob) {
            if (mob instanceof BoneStitcher && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation("riftstrata","geo/bone_stitcher_alt.geo.json");
            return model;
        }
        @Override public ResourceLocation getTextureResource(T mob) {
            if (mob instanceof LongNightBeast.Wendigo) {
                int pigment=Math.floorMod(mob.getUUID().getMostSignificantBits(),3);
                if (pigment==1) return new ResourceLocation("riftstrata","textures/entity/wendigo_ashen.png");
                if (pigment==2) return new ResourceLocation("riftstrata","textures/entity/wendigo_ochre.png");
            }
            if (mob instanceof LongNightBeast.Drowner drowner) {
                int variant = DrownerImmersion.variant(drowner);
                if (variant > 0) return new ResourceLocation("riftstrata", "textures/entity/drowner_variant_" + variant + ".png");
            }
            if (mob instanceof IronMaskPrisoner && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation("riftstrata","textures/entity/iron_mask_prisoner_alt.png");
            if (mob instanceof BoneStitcher && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation("riftstrata","textures/entity/bone_stitcher_alt.png");
            if (mob instanceof AcidBeetle && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation("riftstrata","textures/entity/acid_beetle_ochre.png");
            if (mob instanceof CorpseDog) {
                int v=Math.floorMod(mob.getUUID().hashCode(),3);
                if(v>0)return new ResourceLocation("riftstrata","textures/entity/corpse_dog_worn"+v+".png");
            }
            if (mob instanceof AshFeatherHunter) {
                int v=Math.floorMod(mob.getUUID().hashCode(),3);
                if(v>0)return new ResourceLocation("riftstrata","textures/entity/ash_feather_hunter_worn"+v+".png");
            }
            if (mob instanceof LamplessWatchman watchman && watchman.textureVariant()>0)
                return new ResourceLocation("riftstrata","textures/entity/lampless_watchman_variant_"+watchman.textureVariant()+".png");
            if (mob instanceof SteleBearer && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation("riftstrata","textures/entity/stele_bearer_worn.png");
            if (mob instanceof LongNightBeast.Coffin) {
                int variant=(int)(mob.getUUID().getLeastSignificantBits()&7L);
                if(variant==1)return new ResourceLocation("riftstrata","textures/entity/coffin_revenant_ash.png");
                if(variant>=2)return new ResourceLocation("riftstrata","textures/entity/coffin_revenant_variant_"+variant+".png");
            }
            if (mob instanceof LongNightBeast.Shrieker shrieker && ShriekerImmersion.variant(shrieker)>0)
                return new ResourceLocation("riftstrata","textures/entity/shriek_wraith_variant_"+ShriekerImmersion.variant(shrieker)+".png");
            if (mob instanceof LongNightBeast.Wraith ghost && WraithMotionVisual.neutralMist(ghost))
                return new ResourceLocation("riftstrata","textures/entity/wraith_mist.png");
            if (mob instanceof LongNightBeast.Hag hag && NightHagImmersion.variant(hag)>0)
                return new ResourceLocation("riftstrata","textures/entity/night_hag_variant_"+NightHagImmersion.variant(hag)+".png");
            if (mob instanceof LongNightBeast.Werewolf && (mob.getUUID().getLeastSignificantBits()&1L)!=0)
                return new ResourceLocation("riftstrata","textures/entity/werewolf_ash.png");
            if (mob instanceof RedCladGhost ghost && ghost.textureVariant() > 0)
                return new ResourceLocation("riftstrata", "textures/entity/red_clad_ghost_variant_" + ghost.textureVariant() + ".png");
            return texture;
        }
        @Override public ResourceLocation getAnimationResource(T mob) { return animation; }
    }
}
