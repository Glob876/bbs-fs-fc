package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

/**
 * Film preview reference image overlay settings, used for posing against a guide image.
 * Rendered only inside the editor preview and excluded from video exports and screenshots.
 */
public class ValueReferenceImage extends ValueGroup
{
    public final ValueBoolean enabled = new ValueBoolean("enabled", false);
    public final ValueLink texture = new ValueLink("texture", null);
    public final ValueFloat opacity = new ValueFloat("opacity", 0.4F, 0F, 1F);
    public final ValueFloat scale = new ValueFloat("scale", 1F, 0.1F, 5F);
    public final ValueFloat offsetX = new ValueFloat("offset_x", 0F, -2F, 2F);
    public final ValueFloat offsetY = new ValueFloat("offset_y", 0F, -2F, 2F);
    public final ValueBoolean stretch = new ValueBoolean("stretch", false);
    public final ValueBoolean flipX = new ValueBoolean("flip_x", false);
    public final ValueBoolean smooth = new ValueBoolean("smooth", true);
    public final ValueBoolean cameraOnly = new ValueBoolean("camera_only", true);

    public ValueReferenceImage(String id)
    {
        super(id);

        this.add(this.enabled);
        this.add(this.texture);
        this.add(this.opacity);
        this.add(this.scale);
        this.add(this.offsetX);
        this.add(this.offsetY);
        this.add(this.stretch);
        this.add(this.flipX);
        this.add(this.smooth);
        this.add(this.cameraOnly);
    }

    public void resetTransform()
    {
        this.scale.set(1F);
        this.offsetX.set(0F);
        this.offsetY.set(0F);
        this.flipX.set(false);
    }
}
