package mchorse.bbs_mod.ui.dashboard.textures.skin;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure geometry, UV layout, pose transforms, mirror mapping, and raycasting for a standard
 * 64x64 Minecraft player skin (both Classic 4px and Slim 3px models).
 *
 * <p>Coordinates are in Minecraft pixel units: feet sit at y = 0, top of head at y = 32,
 * front of the character faces +Z, and the character's own right side sits at -X.</p>
 */
public final class SkinModelDefinition
{
    public static final int SKIN_SIZE = 64;

    private SkinModelDefinition()
    {}

    public enum ModelType
    {
        CLASSIC(4),
        SLIM(3);

        public final int armWidth;

        ModelType(int armWidth)
        {
            this.armWidth = armWidth;
        }

        public String shortLabel()
        {
            return this == CLASSIC ? "Classic" : "Slim";
        }

        public String fullLabel()
        {
            return this == CLASSIC ? "Classic (4px)" : "Slim (3px)";
        }
    }

    public enum Pose
    {
        STAND,
        WALK,
        T_POSE;

        public IKey getLabelKey()
        {
            switch (this)
            {
                case WALK:
                    return UIKeys.SKIN_EDITOR_POSE_WALK;
                case T_POSE:
                    return UIKeys.SKIN_EDITOR_POSE_TPOSE;
                case STAND:
                default:
                    return UIKeys.SKIN_EDITOR_POSE_STAND;
            }
        }
    }

    public enum BodyPart
    {
        HEAD,
        TORSO,
        RIGHT_ARM,
        LEFT_ARM,
        RIGHT_LEG,
        LEFT_LEG
    }

    public enum SkinLayerType
    {
        BASE,
        OVERLAY
    }

    public enum BoxId
    {
        HEAD(0, BodyPart.HEAD, SkinLayerType.BASE),
        HAT(1, BodyPart.HEAD, SkinLayerType.OVERLAY),
        TORSO(2, BodyPart.TORSO, SkinLayerType.BASE),
        JACKET(3, BodyPart.TORSO, SkinLayerType.OVERLAY),
        RIGHT_ARM(4, BodyPart.RIGHT_ARM, SkinLayerType.BASE),
        RIGHT_SLEEVE(5, BodyPart.RIGHT_ARM, SkinLayerType.OVERLAY),
        LEFT_ARM(6, BodyPart.LEFT_ARM, SkinLayerType.BASE),
        LEFT_SLEEVE(7, BodyPart.LEFT_ARM, SkinLayerType.OVERLAY),
        RIGHT_LEG(8, BodyPart.RIGHT_LEG, SkinLayerType.BASE),
        RIGHT_PANT(9, BodyPart.RIGHT_LEG, SkinLayerType.OVERLAY),
        LEFT_LEG(10, BodyPart.LEFT_LEG, SkinLayerType.BASE),
        LEFT_PANT(11, BodyPart.LEFT_LEG, SkinLayerType.OVERLAY);

        public static final BoxId[] ALL = values();

        public final int index;
        public final BodyPart part;
        public final SkinLayerType layer;

        BoxId(int index, BodyPart part, SkinLayerType layer)
        {
            this.index = index;
            this.part = part;
            this.layer = layer;
        }

        public BoxId getMirrorPartner()
        {
            switch (this)
            {
                case RIGHT_ARM:
                    return LEFT_ARM;
                case LEFT_ARM:
                    return RIGHT_ARM;
                case RIGHT_SLEEVE:
                    return LEFT_SLEEVE;
                case LEFT_SLEEVE:
                    return RIGHT_SLEEVE;
                case RIGHT_LEG:
                    return LEFT_LEG;
                case LEFT_LEG:
                    return RIGHT_LEG;
                case RIGHT_PANT:
                    return LEFT_PANT;
                case LEFT_PANT:
                    return RIGHT_PANT;
                default:
                    return this;
            }
        }

        public IKey getLabelKey()
        {
            switch (this)
            {
                case HEAD:
                    return UIKeys.SKIN_EDITOR_PART_HEAD;
                case HAT:
                    return UIKeys.SKIN_EDITOR_PART_HAT;
                case TORSO:
                    return UIKeys.SKIN_EDITOR_PART_TORSO;
                case JACKET:
                    return UIKeys.SKIN_EDITOR_PART_JACKET;
                case RIGHT_ARM:
                    return UIKeys.SKIN_EDITOR_PART_RIGHT_ARM;
                case RIGHT_SLEEVE:
                    return UIKeys.SKIN_EDITOR_PART_RIGHT_SLEEVE;
                case LEFT_ARM:
                    return UIKeys.SKIN_EDITOR_PART_LEFT_ARM;
                case LEFT_SLEEVE:
                    return UIKeys.SKIN_EDITOR_PART_LEFT_SLEEVE;
                case RIGHT_LEG:
                    return UIKeys.SKIN_EDITOR_PART_RIGHT_LEG;
                case RIGHT_PANT:
                    return UIKeys.SKIN_EDITOR_PART_RIGHT_PANT;
                case LEFT_LEG:
                    return UIKeys.SKIN_EDITOR_PART_LEFT_LEG;
                case LEFT_PANT:
                default:
                    return UIKeys.SKIN_EDITOR_PART_LEFT_PANT;
            }
        }

        public IKey getShortLabelKey()
        {
            switch (this)
            {
                case HEAD:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_HEAD;
                case HAT:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_HAT;
                case TORSO:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_TORSO;
                case JACKET:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_JACKET;
                case RIGHT_ARM:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_RIGHT_ARM;
                case RIGHT_SLEEVE:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_RIGHT_SLEEVE;
                case LEFT_ARM:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_LEFT_ARM;
                case LEFT_SLEEVE:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_LEFT_SLEEVE;
                case RIGHT_LEG:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_RIGHT_LEG;
                case RIGHT_PANT:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_RIGHT_PANT;
                case LEFT_LEG:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_LEFT_LEG;
                case LEFT_PANT:
                default:
                    return UIKeys.SKIN_EDITOR_PART_SHORT_LEFT_PANT;
            }
        }
    }

    public enum FaceDir
    {
        FRONT(0F, 0F, 1F, 1.00F),
        BACK(0F, 0F, -1F, 0.80F),
        RIGHT(-1F, 0F, 0F, 0.88F),
        LEFT(1F, 0F, 0F, 0.84F),
        TOP(0F, 1F, 0F, 1.06F),
        BOTTOM(0F, -1F, 0F, 0.68F);

        public static final FaceDir[] ALL = values();

        public final float normalX;
        public final float normalY;
        public final float normalZ;
        public final float shade;

        FaceDir(float normalX, float normalY, float normalZ, float shade)
        {
            this.normalX = normalX;
            this.normalY = normalY;
            this.normalZ = normalZ;
            this.shade = shade;
        }

        public Vector3f localNormal()
        {
            return new Vector3f(this.normalX, this.normalY, this.normalZ);
        }

        public IKey getLabelKey()
        {
            switch (this)
            {
                case FRONT:
                    return UIKeys.SKIN_EDITOR_FACE_FRONT;
                case BACK:
                    return UIKeys.SKIN_EDITOR_FACE_BACK;
                case RIGHT:
                    return UIKeys.SKIN_EDITOR_FACE_RIGHT;
                case LEFT:
                    return UIKeys.SKIN_EDITOR_FACE_LEFT;
                case TOP:
                    return UIKeys.SKIN_EDITOR_FACE_TOP;
                case BOTTOM:
                default:
                    return UIKeys.SKIN_EDITOR_FACE_BOTTOM;
            }
        }
    }

    public static final class FaceUvRect
    {
        public final BoxId boxId;
        public final FaceDir face;
        public final int u;
        public final int v;
        public final int w;
        public final int h;

        public FaceUvRect(BoxId boxId, FaceDir face, int u, int v, int w, int h)
        {
            this.boxId = boxId;
            this.face = face;
            this.u = u;
            this.v = v;
            this.w = w;
            this.h = h;
        }

        public boolean contains(int x, int y)
        {
            return x >= this.u && x < this.u + this.w && y >= this.v && y < this.v + this.h;
        }
    }

    public static final class UvRegionSummary
    {
        public final BoxId boxId;
        public final int u;
        public final int v;
        public final int w;
        public final int h;

        public UvRegionSummary(BoxId boxId, int u, int v, int w, int h)
        {
            this.boxId = boxId;
            this.u = u;
            this.v = v;
            this.w = w;
            this.h = h;
        }
    }

    public static final class BoxDef
    {
        public final BoxId id;
        public final int sizeW;
        public final int sizeH;
        public final int sizeD;
        public final float inflate;
        public final Vector3f pivot;
        public final Vector3f localMin;
        public final Vector3f localMax;
        public final int uvU;
        public final int uvV;

        public BoxDef(BoxId id, int sizeW, int sizeH, int sizeD, float inflate,
                      Vector3f pivot, Vector3f localMin, Vector3f localMax, int uvU, int uvV)
        {
            this.id = id;
            this.sizeW = sizeW;
            this.sizeH = sizeH;
            this.sizeD = sizeD;
            this.inflate = inflate;
            this.pivot = pivot;
            this.localMin = localMin;
            this.localMax = localMax;
            this.uvU = uvU;
            this.uvV = uvV;
        }

        public FaceUvRect faceUv(FaceDir face)
        {
            int u = this.uvU;
            int v = this.uvV;
            int w = this.sizeW;
            int h = this.sizeH;
            int d = this.sizeD;

            switch (face)
            {
                case TOP:
                    return new FaceUvRect(this.id, face, u + d, v, w, d);
                case BOTTOM:
                    return new FaceUvRect(this.id, face, u + d + w, v, w, d);
                case RIGHT:
                    return new FaceUvRect(this.id, face, u, v + d, d, h);
                case FRONT:
                    return new FaceUvRect(this.id, face, u + d, v + d, w, h);
                case LEFT:
                    return new FaceUvRect(this.id, face, u + d + w, v + d, d, h);
                case BACK:
                default:
                    return new FaceUvRect(this.id, face, u + d + w + d, v + d, w, h);
            }
        }

        /**
         * Returns [p00, p10, p11, p01] in local box coordinates (with inflate applied),
         * matching UV corners (0,0), (1,0), (1,1), (0,1).
         */
        public Vector3f[] faceQuadLocal(FaceDir face)
        {
            float minX = this.localMin.x - this.inflate;
            float minY = this.localMin.y - this.inflate;
            float minZ = this.localMin.z - this.inflate;
            float maxX = this.localMax.x + this.inflate;
            float maxY = this.localMax.y + this.inflate;
            float maxZ = this.localMax.z + this.inflate;

            switch (face)
            {
                case FRONT:
                    return new Vector3f[] {
                        new Vector3f(minX, maxY, maxZ),
                        new Vector3f(maxX, maxY, maxZ),
                        new Vector3f(maxX, minY, maxZ),
                        new Vector3f(minX, minY, maxZ)
                    };
                case BACK:
                    return new Vector3f[] {
                        new Vector3f(maxX, maxY, minZ),
                        new Vector3f(minX, maxY, minZ),
                        new Vector3f(minX, minY, minZ),
                        new Vector3f(maxX, minY, minZ)
                    };
                case RIGHT:
                    return new Vector3f[] {
                        new Vector3f(minX, maxY, minZ),
                        new Vector3f(minX, maxY, maxZ),
                        new Vector3f(minX, minY, maxZ),
                        new Vector3f(minX, minY, minZ)
                    };
                case LEFT:
                    return new Vector3f[] {
                        new Vector3f(maxX, maxY, maxZ),
                        new Vector3f(maxX, maxY, minZ),
                        new Vector3f(maxX, minY, minZ),
                        new Vector3f(maxX, minY, maxZ)
                    };
                case TOP:
                    return new Vector3f[] {
                        new Vector3f(minX, maxY, minZ),
                        new Vector3f(maxX, maxY, minZ),
                        new Vector3f(maxX, maxY, maxZ),
                        new Vector3f(minX, maxY, maxZ)
                    };
                case BOTTOM:
                default:
                    return new Vector3f[] {
                        new Vector3f(minX, minY, maxZ),
                        new Vector3f(maxX, minY, maxZ),
                        new Vector3f(maxX, minY, minZ),
                        new Vector3f(minX, minY, minZ)
                    };
            }
        }

        public Matrix4f worldTransform(Pose pose)
        {
            Matrix4f matrix = new Matrix4f();

            matrix.translate(this.pivot);
            applyPoseRotation(matrix, this.id.part, pose);

            return matrix;
        }
    }

    public static final class RayHit
    {
        public final BoxId boxId;
        public final FaceDir face;
        public final int u;
        public final int v;
        public final float distance;

        public RayHit(BoxId boxId, FaceDir face, int u, int v, float distance)
        {
            this.boxId = boxId;
            this.face = face;
            this.u = u;
            this.v = v;
            this.distance = distance;
        }
    }

    public static void applyPoseRotation(Matrix4f matrix, BodyPart part, Pose pose)
    {
        if (pose == Pose.WALK)
        {
            float angle = (float) Math.toRadians(28.0);

            switch (part)
            {
                case RIGHT_ARM:
                    matrix.rotateX(-angle);
                    break;
                case LEFT_ARM:
                    matrix.rotateX(angle);
                    break;
                case RIGHT_LEG:
                    matrix.rotateX(angle);
                    break;
                case LEFT_LEG:
                    matrix.rotateX(-angle);
                    break;
                case HEAD:
                    matrix.rotateY((float) Math.toRadians(6.0));
                    break;
                default:
                    break;
            }
        }
        else if (pose == Pose.T_POSE)
        {
            float spread = (float) Math.toRadians(78.0);

            if (part == BodyPart.RIGHT_ARM)
            {
                matrix.rotateZ(-spread);
            }
            else if (part == BodyPart.LEFT_ARM)
            {
                matrix.rotateZ(spread);
            }
        }
    }

    public static BoxDef[] buildBoxes(ModelType modelType)
    {
        int armWidth = modelType.armWidth;
        float armHalf = armWidth * 0.5F;
        float rightArmCenterX = -4.0F - armHalf;
        float leftArmCenterX = 4.0F + armHalf;

        return new BoxDef[] {
            new BoxDef(BoxId.HEAD, 8, 8, 8, 0.0F,
                new Vector3f(0.0F, 24.0F, 0.0F), new Vector3f(-4.0F, 0.0F, -4.0F), new Vector3f(4.0F, 8.0F, 4.0F), 0, 0),
            new BoxDef(BoxId.HAT, 8, 8, 8, 0.5F,
                new Vector3f(0.0F, 24.0F, 0.0F), new Vector3f(-4.0F, 0.0F, -4.0F), new Vector3f(4.0F, 8.0F, 4.0F), 32, 0),
            new BoxDef(BoxId.TORSO, 8, 12, 4, 0.0F,
                new Vector3f(0.0F, 24.0F, 0.0F), new Vector3f(-4.0F, -12.0F, -2.0F), new Vector3f(4.0F, 0.0F, 2.0F), 16, 16),
            new BoxDef(BoxId.JACKET, 8, 12, 4, 0.25F,
                new Vector3f(0.0F, 24.0F, 0.0F), new Vector3f(-4.0F, -12.0F, -2.0F), new Vector3f(4.0F, 0.0F, 2.0F), 16, 32),
            new BoxDef(BoxId.RIGHT_ARM, armWidth, 12, 4, 0.0F,
                new Vector3f(rightArmCenterX, 22.0F, 0.0F), new Vector3f(-armHalf, -10.0F, -2.0F), new Vector3f(armHalf, 2.0F, 2.0F), 40, 16),
            new BoxDef(BoxId.RIGHT_SLEEVE, armWidth, 12, 4, 0.25F,
                new Vector3f(rightArmCenterX, 22.0F, 0.0F), new Vector3f(-armHalf, -10.0F, -2.0F), new Vector3f(armHalf, 2.0F, 2.0F), 40, 32),
            new BoxDef(BoxId.LEFT_ARM, armWidth, 12, 4, 0.0F,
                new Vector3f(leftArmCenterX, 22.0F, 0.0F), new Vector3f(-armHalf, -10.0F, -2.0F), new Vector3f(armHalf, 2.0F, 2.0F), 32, 48),
            new BoxDef(BoxId.LEFT_SLEEVE, armWidth, 12, 4, 0.25F,
                new Vector3f(leftArmCenterX, 22.0F, 0.0F), new Vector3f(-armHalf, -10.0F, -2.0F), new Vector3f(armHalf, 2.0F, 2.0F), 48, 48),
            new BoxDef(BoxId.RIGHT_LEG, 4, 12, 4, 0.0F,
                new Vector3f(-2.0F, 12.0F, 0.0F), new Vector3f(-2.0F, -12.0F, -2.0F), new Vector3f(2.0F, 0.0F, 2.0F), 0, 16),
            new BoxDef(BoxId.RIGHT_PANT, 4, 12, 4, 0.25F,
                new Vector3f(-2.0F, 12.0F, 0.0F), new Vector3f(-2.0F, -12.0F, -2.0F), new Vector3f(2.0F, 0.0F, 2.0F), 0, 32),
            new BoxDef(BoxId.LEFT_LEG, 4, 12, 4, 0.0F,
                new Vector3f(2.0F, 12.0F, 0.0F), new Vector3f(-2.0F, -12.0F, -2.0F), new Vector3f(2.0F, 0.0F, 2.0F), 16, 48),
            new BoxDef(BoxId.LEFT_PANT, 4, 12, 4, 0.25F,
                new Vector3f(2.0F, 12.0F, 0.0F), new Vector3f(-2.0F, -12.0F, -2.0F), new Vector3f(2.0F, 0.0F, 2.0F), 0, 48)
        };
    }

    public static BoxDef getBox(BoxId id, ModelType modelType)
    {
        BoxDef[] boxes = buildBoxes(modelType);

        return boxes[id.index];
    }

    public static FaceUvRect findFaceAtUv(int u, int v, ModelType modelType)
    {
        BoxDef[] boxes = buildBoxes(modelType);

        for (BoxDef box : boxes)
        {
            for (FaceDir face : FaceDir.ALL)
            {
                FaceUvRect rect = box.faceUv(face);

                if (rect.contains(u, v))
                {
                    return rect;
                }
            }
        }

        return null;
    }

    public static FaceUvRect[] boxUvBounds(BoxId boxId, ModelType modelType)
    {
        BoxDef box = getBox(boxId, modelType);
        FaceUvRect[] rects = new FaceUvRect[FaceDir.ALL.length];

        for (int i = 0; i < FaceDir.ALL.length; i++)
        {
            rects[i] = box.faceUv(FaceDir.ALL[i]);
        }

        return rects;
    }

    public static int[] mirrorPixelX(int u, int v, ModelType modelType)
    {
        FaceUvRect sourceRect = findFaceAtUv(u, v, modelType);

        if (sourceRect == null)
        {
            return null;
        }

        int localX = u - sourceRect.u;
        int localY = v - sourceRect.v;

        BoxId partnerBoxId = sourceRect.boxId.getMirrorPartner();
        FaceDir partnerFace = sourceRect.face;

        if (sourceRect.face == FaceDir.RIGHT)
        {
            partnerFace = FaceDir.LEFT;
        }
        else if (sourceRect.face == FaceDir.LEFT)
        {
            partnerFace = FaceDir.RIGHT;
        }

        BoxDef partnerBox = getBox(partnerBoxId, modelType);
        FaceUvRect targetRect = partnerBox.faceUv(partnerFace);
        int mirroredX = Math.max(0, targetRect.w - 1 - localX);
        int targetU = targetRect.u + mirroredX;
        int targetV = targetRect.v + localY;

        if (targetU < 0 || targetU >= SKIN_SIZE || targetV < 0 || targetV >= SKIN_SIZE)
        {
            return null;
        }

        return new int[] {targetU, targetV};
    }

    public static List<UvRegionSummary> uvRegionSummaries(ModelType modelType)
    {
        BoxDef[] boxes = buildBoxes(modelType);
        List<UvRegionSummary> list = new ArrayList<>(boxes.length);

        for (BoxDef box : boxes)
        {
            int totalW = 2 * box.sizeD + 2 * box.sizeW;
            int totalH = box.sizeD + box.sizeH;

            list.add(new UvRegionSummary(box.id, box.uvU, box.uvV, totalW, totalH));
        }

        return list;
    }

    /**
     * Converts a legacy 64x32 skin into modern 64x64 format by copying and mirroring the right
     * leg and right arm onto the left leg and left arm UV slots.
     */
    public static int[] convert64x32To64x64(Pixels source)
    {
        int[] destination = new int[SKIN_SIZE * SKIN_SIZE];
        int copyW = Math.min(SKIN_SIZE, source.width);
        int copyH = Math.min(32, source.height);

        for (int y = 0; y < copyH; y++)
        {
            for (int x = 0; x < copyW; x++)
            {
                Color color = source.getColor(x, y);

                if (color != null)
                {
                    destination[y * SKIN_SIZE + x] = color.getARGBColor();
                }
            }
        }

        BoxDef[] boxes = buildBoxes(ModelType.CLASSIC);
        BoxId[][] pairs = new BoxId[][] {
            {BoxId.RIGHT_LEG, BoxId.LEFT_LEG},
            {BoxId.RIGHT_ARM, BoxId.LEFT_ARM}
        };

        for (BoxId[] pair : pairs)
        {
            BoxDef srcBox = boxes[pair[0].index];
            BoxDef dstBox = boxes[pair[1].index];

            for (FaceDir face : FaceDir.ALL)
            {
                FaceUvRect srcRect = srcBox.faceUv(face);
                FaceDir targetFace = face;

                if (face == FaceDir.RIGHT)
                {
                    targetFace = FaceDir.LEFT;
                }
                else if (face == FaceDir.LEFT)
                {
                    targetFace = FaceDir.RIGHT;
                }

                FaceUvRect dstRect = dstBox.faceUv(targetFace);

                for (int ly = 0; ly < srcRect.h; ly++)
                {
                    for (int lx = 0; lx < srcRect.w; lx++)
                    {
                        int su = srcRect.u + lx;
                        int sv = srcRect.v + ly;
                        int du = dstRect.u + (dstRect.w - 1 - lx);
                        int dv = dstRect.v + ly;

                        destination[dv * SKIN_SIZE + du] = destination[sv * SKIN_SIZE + su];
                    }
                }
            }
        }

        return destination;
    }

    public static RayHit raycast(Vector3f rayOrigin, Vector3f rayDir, ModelType modelType, Pose pose,
                                 boolean[] visibility, SkinCanvas canvas, boolean skipTransparentOverlay)
    {
        BoxDef[] boxes = buildBoxes(modelType);
        List<RayHit> hits = new ArrayList<>();

        for (int i = 0; i < boxes.length; i++)
        {
            if (visibility != null && i < visibility.length && !visibility[i])
            {
                continue;
            }

            BoxDef box = boxes[i];
            Matrix4f world = box.worldTransform(pose);
            Matrix4f invWorld = new Matrix4f(world).invert();

            Vector4f localOrigin4 = new Vector4f(rayOrigin.x, rayOrigin.y, rayOrigin.z, 1.0F);
            Vector4f localDir4 = new Vector4f(rayDir.x, rayDir.y, rayDir.z, 0.0F);

            invWorld.transform(localOrigin4);
            invWorld.transform(localDir4);

            Vector3f localOrigin = new Vector3f(localOrigin4.x, localOrigin4.y, localOrigin4.z);
            Vector3f localDir = new Vector3f(localDir4.x, localDir4.y, localDir4.z);

            for (FaceDir face : FaceDir.ALL)
            {
                Vector3f normal = face.localNormal();
                float denom = localDir.dot(normal);

                if (denom >= -1e-5F)
                {
                    continue;
                }

                Vector3f[] quad = box.faceQuadLocal(face);
                Vector3f p00 = quad[0];
                Vector3f p10 = quad[1];
                Vector3f p01 = quad[3];

                Vector3f toPlane = new Vector3f(p00).sub(localOrigin);
                float tHit = toPlane.dot(normal) / denom;

                if (tHit <= 0.0F)
                {
                    continue;
                }

                Vector3f localHit = new Vector3f(localDir).mul(tHit).add(localOrigin);
                Vector3f delta = new Vector3f(localHit).sub(p00);
                Vector3f edgeU = new Vector3f(p10).sub(p00);
                Vector3f edgeV = new Vector3f(p01).sub(p00);

                float lenSqU = edgeU.lengthSquared();
                float lenSqV = edgeV.lengthSquared();

                if (lenSqU <= 1e-8F || lenSqV <= 1e-8F)
                {
                    continue;
                }

                float s = delta.dot(edgeU) / lenSqU;
                float t = delta.dot(edgeV) / lenSqV;

                if (s < 0.0F || s > 1.0F || t < 0.0F || t > 1.0F)
                {
                    continue;
                }

                FaceUvRect rect = box.faceUv(face);
                int lx = Math.max(0, Math.min(rect.w - 1, (int) Math.floor(s * rect.w)));
                int ly = Math.max(0, Math.min(rect.h - 1, (int) Math.floor(t * rect.h)));
                int u = rect.u + lx;
                int v = rect.v + ly;

                if (skipTransparentOverlay && box.id.layer == SkinLayerType.OVERLAY && canvas != null)
                {
                    int pixel = canvas.getPixel(u, v);
                    int alpha = (pixel >>> 24) & 0xFF;

                    if (alpha == 0)
                    {
                        continue;
                    }
                }

                Vector4f worldHit4 = new Vector4f(localHit.x, localHit.y, localHit.z, 1.0F);
                world.transform(worldHit4);

                Vector3f diff = new Vector3f(worldHit4.x, worldHit4.y, worldHit4.z).sub(rayOrigin);
                float worldDist = diff.length();

                hits.add(new RayHit(box.id, face, u, v, worldDist));
            }
        }

        if (hits.isEmpty())
        {
            return null;
        }

        hits.sort(Comparator.comparingDouble((hit) -> hit.distance));

        return hits.get(0);
    }
}
