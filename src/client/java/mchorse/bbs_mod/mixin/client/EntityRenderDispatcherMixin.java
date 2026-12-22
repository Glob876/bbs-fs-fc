package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.client.renderer.MorphRenderer;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.selectors.ISelectorOwnerProvider;
import mchorse.bbs_mod.selectors.SelectorOwner;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin
{
    @WrapOperation(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/entity/EntityRenderer;render(Lnet/minecraft/entity/Entity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"
        )
    )
    private <E extends Entity> void wrapRender(EntityRenderer<E> renderer, E entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp, int light, Operation<Void> original)
    {
        if (entity instanceof LivingEntity livingEntity && livingEntity instanceof ISelectorOwnerProvider provider)
        {
            SelectorOwner owner = provider.getOwner();

            owner.check();

            Form form = owner.getForm();

            if (form != null)
            {
                float whiteOverlayProgress = 0;

                if (renderer instanceof LivingEntityRendererInvoker invoker)
                {
                    whiteOverlayProgress = invoker.bbs$getAnimationCounter(livingEntity, tickDelta);
                }

                int o = LivingEntityRenderer.getOverlay(livingEntity, whiteOverlayProgress);

                if (MorphRenderer.renderLivingEntityForm(livingEntity, owner, form, tickDelta, matrices, light, o))
                {
                    return;
                }
            }
        }

        original.call(renderer, entity, yaw, tickDelta, matrices, vcp, light);
    }
}