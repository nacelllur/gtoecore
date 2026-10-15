package com.gtoecore.client;

import com.gtoecore.objdemo.ObjDemoModels;
import com.gtoecore.objdemo.ObjDemoTextures;
import com.gtoecore.objdemo.RigGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.renderable.CompositeRenderable;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * ad_astra {@code lander} 实体的渲染接管 —— 按「来源火箭 tier」选 OBJ。
 *
 * <h2>tier 从哪来（javap 实证）</h2>
 * <p>{@code ModUtils.land()} 生成 Lander 后，把 {@code Rocket.getDropStack()}
 * （= 对应 tier 的火箭物品）放进 {@code Lander.inventory()} 的 <b>0 号位</b>。
 * VehicleContainer 走 {@code m_7797_/m_7927_}（NBT 列表）序列化同步。所以
 * <b>渲染时直接读实体 NBT 里的库存列表</b>即可拿到 tier —— 无需事件、无需 mixin。</p>
 *
 * <h2>四个返回/在轨形态</h2>
 * <table>
 *   <tr><th>tier</th><th>OBJ</th><th>形态</th><th>SCALE(=3/span)</th><th>高度(格)</th></tr>
 *   <tr><td>1</td><td>quad_s1_return.obj</td><td>一级返回（RDRE+栅格翼+着陆腿）</td><td>0.1932</td><td>8.42</td></tr>
 *   <tr><td>2</td><td>quad_s2_return.obj</td><td>二级返回（倒装栅格翼+真空机）</td><td>0.2613</td><td>8.70</td></tr>
 *   <tr><td>3</td><td>quad_s3_return.obj</td><td>三级返回（氢氧+窗口热瓦）</td><td>0.4594</td><td>7.40</td></tr>
 *   <tr><td>4</td><td>quad_s4_orbital.obj</td><td>在轨（核电拖船+光伏伞面）</td><td>0.2415</td><td>2.25</td></tr>
 * </table>
 */
@OnlyIn(Dist.CLIENT)
public final class LanderRigRenderer extends EntityRenderer<Entity> {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final ResourceLocation LANDER_ID = new ResourceLocation("ad_astra", "lander");

    private static final String[] NO_ANIMATED = new String[0];
    private static final double MAX_DIST_SQ = 512.0 * 512.0;
    private static final String[] INV_KEYS = {"Items", "Inventory", "inventory"};

    private record TierConfig(String objPath, float scale, double height) {}

    private static final TierConfig[] CONFIGS = {
            new TierConfig("obj/quad_s1_return.obj",  3.0F / 15.53F, 8.42D),
            new TierConfig("obj/quad_s2_return.obj",  3.0F / 11.48F, 8.70D),
            new TierConfig("obj/quad_s3_return.obj",  3.0F / 6.53F,  7.40D),
            new TierConfig("obj/quad_s4_orbital.obj", 3.0F / 12.42F, 2.25D),
    };

    private boolean loggedFirstFrame = false;

    public LanderRigRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    public net.minecraft.resources.ResourceLocation getTextureLocation(Entity entity) {
        return new net.minecraft.resources.ResourceLocation("gtoecore", "textures/block/obj/obj_white.png");
    }

    @Override
    protected boolean shouldShowName(Entity entity) {
        return false;
    }

    @Override
    public boolean shouldRender(Entity entity, Frustum frustum,
                                double camX, double camY, double camZ) {
        if (entity.noCulling) return true;
        if (entity.distanceToSqr(camX, camY, camZ) > MAX_DIST_SQ) return false;
        TierConfig cfg = CONFIGS[tierOf(entity) - 1];
        AABB box = new AABB(
                entity.getX() - 1.6, entity.getY() - 0.5, entity.getZ() - 1.6,
                entity.getX() + 1.6, entity.getY() + cfg.height + 0.5, entity.getZ() + 1.6);
        return frustum.isVisible(box);
    }

    /**
     * 从实体 NBT 的库存列表里找 {@code ad_astra:tier_N_rocket} 物品，反推 tier（1~4）。
     * 读不到（库存未同步 / 玩家已取走）回落 1。
     */
    private static int tierOf(Entity entity) {
        if (!LANDER_ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))) {
            return 1;
        }
        CompoundTag nbt;
        try {
            nbt = entity.saveWithoutId(new CompoundTag());
        } catch (Throwable t) {
            return 1;
        }
        for (String key : INV_KEYS) {
            if (!nbt.contains(key, Tag.TAG_LIST)) {
                continue;
            }
            ListTag items = nbt.getList(key, Tag.TAG_COMPOUND);
            for (int i = 0; i < items.size(); i++) {
                String id = items.getCompound(i).getString("id");
                if (id.startsWith("ad_astra:tier_") && id.endsWith("_rocket")) {
                    String mid = id.substring("ad_astra:tier_".length(), id.length() - "_rocket".length());
                    try {
                        return Mth.clamp(Integer.parseInt(mid), 1, 4);
                    } catch (NumberFormatException ignored) {
                        // 忽略，继续找
                    }
                }
            }
        }
        return 1;
    }

    @Override
    public void render(Entity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        TierConfig cfg = CONFIGS[tierOf(entity) - 1];

        RigGeometry.Split split = RigGeometry.of(cfg.objPath(), NO_ANIMATED);
        if (split == null) {
            if (!loggedFirstFrame) {
                loggedFirstFrame = true;
                LOGGER.warn("[gtoecore] lander OBJ unavailable ({})", cfg.objPath());
            }
            return;
        }
        if (!loggedFirstFrame) {
            loggedFirstFrame = true;
            LOGGER.info("[gtoecore] lander renderer drew FIRST FRAME ({})", cfg.objPath());
        }

        float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
        float snappedYaw = Math.round(yaw / 90.0F) * 90.0F;
        float residualYaw = yaw - snappedYaw;

        Matrix4f bakePose = new Matrix4f();
        if (snappedYaw != 0.0F) bakePose.rotateY((float) Math.toRadians(snappedYaw));
        bakePose.rotateX((float) Math.toRadians(-90.0F));
        if (cfg.scale() != 1.0F) bakePose.scale(cfg.scale(), cfg.scale(), cfg.scale());

        RigBakedMesh mesh = RigBakedMesh.get(getClass(), cfg.objPath(), bakePose,
                Float.floatToIntBits(snappedYaw), LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, split.statics());

        poseStack.pushPose();
        if (residualYaw != 0.0F) poseStack.mulPose(Axis.YP.rotationDegrees(residualYaw));
        mesh.draw(poseStack);
        poseStack.popPose();
    }
}
