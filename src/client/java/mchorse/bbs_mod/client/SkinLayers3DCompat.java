package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.ModelInstance;
import net.fabricmc.loader.api.FabricLoader;

import java.util.Map;
import java.util.Set;

/**
 * Integrates BBS player models with the optional {@code skinlayers3d} mod.
 * When {@code skinlayers3d} is installed, vanilla players are already rendered
 * with volumetric outer layers by that mod; this helper swaps BBS's flat
 * player models to their matching built-in {@code _3d} equivalents at render
 * time without mutating saved form data, and identifies Emoticons models whose
 * BOBJ meshes receive procedural 3D outer layers on load.
 */
public final class SkinLayers3DCompat
{
    public static final String MOD_ID = "skinlayers3d";

    private static final Map<String, String> LAYERED_MODEL_MAP = Map.of(
        "player/steve", "player/steve_3d",
        "player/alex", "player/alex_3d",
        "player/steve_bends", "player/steve_bends_3d",
        "player/alex_bends", "player/alex_bends_3d"
    );

    private static final Set<String> EMOTICONS_MODELS = Set.of(
        "emoticons/steve",
        "emoticons/alex",
        "emoticons/steve_simple",
        "emoticons/alex_simple"
    );

    private static Boolean modLoaded;

    private SkinLayers3DCompat()
    {}

    /**
     * Returns whether the {@code skinlayers3d} mod is currently loaded.
     */
    public static boolean isActive()
    {
        if (modLoaded == null)
        {
            modLoaded = FabricLoader.getInstance().isModLoaded(MOD_ID);
        }

        return modLoaded;
    }

    /**
     * Returns whether the given model ID is one of the built-in Emoticons player
     * models that should have its outer skin layers extruded into 3D voxels.
     */
    public static boolean isEmoticonsModel(String modelId)
    {
        if (modelId == null || modelId.isEmpty())
        {
            return false;
        }

        return EMOTICONS_MODELS.contains(modelId);
    }

    /**
     * Returns the volumetric 3D-layer equivalent for a flat player model id,
     * or {@code null} when no mapping exists or the target model is unavailable.
     */
    public static ModelInstance resolve3DModel(String modelId)
    {
        if (modelId == null || modelId.isEmpty())
        {
            return null;
        }

        String layeredId = LAYERED_MODEL_MAP.get(modelId);

        if (layeredId == null)
        {
            return null;
        }

        return BBSModClient.getModels().getModel(layeredId);
    }
}
