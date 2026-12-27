package mchorse.bbs_mod.cubic.model.bobj;

import mchorse.bbs_mod.bobj.BOBJLoader;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates volumetric 3D outer-layer voxels for built-in Emoticons BOBJ player models
 * ({@code emoticons/steve}, {@code emoticons/alex}, {@code emoticons/steve_simple},
 * {@code emoticons/alex_simple}) when the {@code skinlayers3d} mod is loaded.
 *
 * <p>The base skin triangles are copied verbatim. Triangles whose UV centroid falls inside
 * one of the six vanilla 64x64 outer-layer regions (hat, jacket, sleeves, pants) are paired
 * into quads, subdivided into 1x1-pixel cells with bilinearly interpolated positions and bone
 * weights, and extruded into closed six-sided prisms matching the depth of {@code player/*_3d}.
 */
public final class Emoticons3DLayerBuilder
{
    private static final float SKIN_SIZE = 64F;

    /**
     * Emoticons outer layers are already offset 0.25 px (0.015625 units) outside the base skin.
     * Pushing outward by 0.009375 places the outer face at 0.40 px, matching {@code player/*_3d}.
     */
    private static final float OUTER_OFFSET = 0.009375F;

    /**
     * Pulling inward by 0.016625 tucks the inner face 0.001 units beneath the base skin surface
     * to avoid Z-fighting while keeping the voxel prism anchored to the body.
     */
    private static final float INNER_OFFSET = -0.016625F;

    private Emoticons3DLayerBuilder()
    {}

    /**
     * Returns a new list of compiled meshes with outer skin layers converted into 3D voxels.
     */
    public static List<BOBJLoader.CompiledData> build(List<BOBJLoader.CompiledData> sourceMeshes)
    {
        List<BOBJLoader.CompiledData> result = new ArrayList<>(sourceMeshes.size());

        for (BOBJLoader.CompiledData source : sourceMeshes)
        {
            result.add(buildMesh(source));
        }

        return result;
    }

    private static BOBJLoader.CompiledData buildMesh(BOBJLoader.CompiledData source)
    {
        int triangleCount = source.posData.length / 9;
        MeshBuffer output = new MeshBuffer();
        Map<QuadKey, List<Integer>> outerQuads = new LinkedHashMap<>();

        for (int triIndex = 0; triIndex < triangleCount; triIndex++)
        {
            int v0 = triIndex * 3;
            int v1 = v0 + 1;
            int v2 = v0 + 2;

            float centerU = (source.texData[v0 * 2] + source.texData[v1 * 2] + source.texData[v2 * 2]) / 3F;
            float centerV = (source.texData[v0 * 2 + 1] + source.texData[v1 * 2 + 1] + source.texData[v2 * 2 + 1]) / 3F;

            if (!isOuterLayerUV(centerU, centerV))
            {
                copyTriangle(source, v0, v1, v2, output);
                continue;
            }

            QuadKey key = createQuadKey(source, v0, v1, v2);
            List<Integer> pair = outerQuads.computeIfAbsent(key, (k) -> new ArrayList<>(2));
            pair.add(triIndex);
        }

        for (List<Integer> group : outerQuads.values())
        {
            if (group.size() == 2)
            {
                emitExtrudedQuadPair(source, group.get(0), group.get(1), output);
            }
            else
            {
                /* Fallback: preserve any unexpected unpaired triangle without losing geometry. */
                for (int triIndex : group)
                {
                    int v0 = triIndex * 3;
                    copyTriangle(source, v0, v0 + 1, v0 + 2, output);
                }
            }
        }

        return output.toCompiledData(source.mesh);
    }

    /**
     * Checks whether a UV coordinate (with v = 0 at the top of the 64x64 texture) lies inside
     * one of the six vanilla Minecraft outer-layer regions.
     */
    private static boolean isOuterLayerUV(float u, float v)
    {
        float px = u * SKIN_SIZE;
        float py = v * SKIN_SIZE;

        boolean isHat = px >= 32F && px < 64F && py >= 0F && py < 16F;
        boolean isJacket = px >= 16F && px < 40F && py >= 32F && py < 48F;
        boolean isRightSleeve = px >= 40F && px < 56F && py >= 32F && py < 48F;
        boolean isLeftSleeve = px >= 48F && px < 64F && py >= 48F && py < 64F;
        boolean isRightPant = px >= 0F && px < 16F && py >= 32F && py < 48F;
        boolean isLeftPant = px >= 0F && px < 16F && py >= 48F && py < 64F;

        return isHat || isJacket || isRightSleeve || isLeftSleeve || isRightPant || isLeftPant;
    }

    private static QuadKey createQuadKey(BOBJLoader.CompiledData source, int v0, int v1, int v2)
    {
        int nx = Math.round(source.normData[v0 * 3]);
        int ny = Math.round(source.normData[v0 * 3 + 1]);
        int nz = Math.round(source.normData[v0 * 3 + 2]);

        float minU = Math.min(source.texData[v0 * 2], Math.min(source.texData[v1 * 2], source.texData[v2 * 2]));
        float maxU = Math.max(source.texData[v0 * 2], Math.max(source.texData[v1 * 2], source.texData[v2 * 2]));
        float minV = Math.min(source.texData[v0 * 2 + 1], Math.min(source.texData[v1 * 2 + 1], source.texData[v2 * 2 + 1]));
        float maxV = Math.max(source.texData[v0 * 2 + 1], Math.max(source.texData[v1 * 2 + 1], source.texData[v2 * 2 + 1]));

        int qMinU = Math.round(minU * SKIN_SIZE * 10F);
        int qMaxU = Math.round(maxU * SKIN_SIZE * 10F);
        int qMinV = Math.round(minV * SKIN_SIZE * 10F);
        int qMaxV = Math.round(maxV * SKIN_SIZE * 10F);

        return new QuadKey(nx, ny, nz, qMinU, qMaxU, qMinV, qMaxV);
    }

    private static void emitExtrudedQuadPair(BOBJLoader.CompiledData source, int triA, int triB, MeshBuffer output)
    {
        int[] indices = new int[] {
            triA * 3, triA * 3 + 1, triA * 3 + 2,
            triB * 3, triB * 3 + 1, triB * 3 + 2
        };

        float minU = Float.POSITIVE_INFINITY;
        float maxU = Float.NEGATIVE_INFINITY;
        float minV = Float.POSITIVE_INFINITY;
        float maxV = Float.NEGATIVE_INFINITY;

        for (int index : indices)
        {
            float u = source.texData[index * 2];
            float v = source.texData[index * 2 + 1];

            if (u < minU) minU = u;
            if (u > maxU) maxU = u;
            if (v < minV) minV = v;
            if (v > maxV) maxV = v;
        }

        VertexData c00 = null;
        VertexData c10 = null;
        VertexData c11 = null;
        VertexData c01 = null;

        for (int index : indices)
        {
            float u = source.texData[index * 2];
            float v = source.texData[index * 2 + 1];
            boolean isMaxU = Math.abs(u - maxU) < Math.abs(u - minU);
            boolean isMaxV = Math.abs(v - maxV) < Math.abs(v - minV);

            if (!isMaxU && !isMaxV && c00 == null)
            {
                c00 = readVertex(source, index);
            }
            else if (isMaxU && !isMaxV && c10 == null)
            {
                c10 = readVertex(source, index);
            }
            else if (isMaxU && isMaxV && c11 == null)
            {
                c11 = readVertex(source, index);
            }
            else if (!isMaxU && isMaxV && c01 == null)
            {
                c01 = readVertex(source, index);
            }
        }

        if (c00 == null || c10 == null || c11 == null || c01 == null)
        {
            copyTriangle(source, indices[0], indices[1], indices[2], output);
            copyTriangle(source, indices[3], indices[4], indices[5], output);
            return;
        }

        Vector3f faceNormal = new Vector3f(
            source.normData[indices[0] * 3],
            source.normData[indices[0] * 3 + 1],
            source.normData[indices[0] * 3 + 2]
        );

        if (faceNormal.lengthSquared() < 1e-6F)
        {
            Vector3f edgeA = new Vector3f(c10.pos).sub(c00.pos);
            Vector3f edgeB = new Vector3f(c01.pos).sub(c00.pos);
            faceNormal.set(edgeA).cross(edgeB);
        }

        faceNormal.normalize();
        Vector3f inwardNormal = new Vector3f(faceNormal).negate();

        int cols = Math.max(1, Math.round((maxU - minU) * SKIN_SIZE));
        int rows = Math.max(1, Math.round((maxV - minV) * SKIN_SIZE));
        float spanU = maxU - minU;
        float spanV = maxV - minV;

        for (int row = 0; row < rows; row++)
        {
            float sv0 = row / (float) rows;
            float sv1 = (row + 1) / (float) rows;
            float pixelV = minV + ((row + 0.5F) / (float) rows) * spanV;

            for (int col = 0; col < cols; col++)
            {
                float su0 = col / (float) cols;
                float su1 = (col + 1) / (float) cols;
                float pixelU = minU + ((col + 0.5F) / (float) cols) * spanU;

                VertexData p00 = bilerpVertex(c00, c10, c11, c01, su0, sv0);
                VertexData p10 = bilerpVertex(c00, c10, c11, c01, su1, sv0);
                VertexData p11 = bilerpVertex(c00, c10, c11, c01, su1, sv1);
                VertexData p01 = bilerpVertex(c00, c10, c11, c01, su0, sv1);

                VertexData o00 = offsetVertex(p00, faceNormal, OUTER_OFFSET);
                VertexData o10 = offsetVertex(p10, faceNormal, OUTER_OFFSET);
                VertexData o11 = offsetVertex(p11, faceNormal, OUTER_OFFSET);
                VertexData o01 = offsetVertex(p01, faceNormal, OUTER_OFFSET);

                VertexData i00 = offsetVertex(p00, faceNormal, INNER_OFFSET);
                VertexData i10 = offsetVertex(p10, faceNormal, INNER_OFFSET);
                VertexData i11 = offsetVertex(p11, faceNormal, INNER_OFFSET);
                VertexData i01 = offsetVertex(p01, faceNormal, INNER_OFFSET);

                Vector3f center = new Vector3f(o00.pos)
                    .add(o10.pos).add(o11.pos).add(o01.pos)
                    .add(i00.pos).add(i10.pos).add(i11.pos).add(i01.pos)
                    .mul(1F / 8F);

                /* Outer face and inner face. */
                emitOrientedQuad(output, o00, o10, o11, o01, faceNormal, pixelU, pixelV);
                emitOrientedQuad(output, i00, i01, i11, i10, inwardNormal, pixelU, pixelV);

                /* Four connecting side walls. */
                emitSideWall(output, o00, o10, i10, i00, center, pixelU, pixelV);
                emitSideWall(output, o10, o11, i11, i10, center, pixelU, pixelV);
                emitSideWall(output, o11, o01, i01, i11, center, pixelU, pixelV);
                emitSideWall(output, o01, o00, i00, i01, center, pixelU, pixelV);
            }
        }
    }

    private static void emitSideWall(
        MeshBuffer output,
        VertexData a,
        VertexData b,
        VertexData c,
        VertexData d,
        Vector3f voxelCenter,
        float u,
        float v
    )
    {
        Vector3f edgeAB = new Vector3f(b.pos).sub(a.pos);
        Vector3f edgeAD = new Vector3f(d.pos).sub(a.pos);
        Vector3f sideNormal = new Vector3f(edgeAB).cross(edgeAD);

        if (sideNormal.lengthSquared() < 1e-10F)
        {
            return;
        }

        sideNormal.normalize();

        /* Make sure the side normal points away from the voxel center. */
        Vector3f faceCenter = new Vector3f(a.pos).add(b.pos).add(c.pos).add(d.pos).mul(0.25F);
        Vector3f outwardDir = faceCenter.sub(voxelCenter);

        if (sideNormal.dot(outwardDir) < 0F)
        {
            sideNormal.negate();
        }

        emitOrientedQuad(output, a, b, c, d, sideNormal, u, v);
    }

    private static void emitOrientedQuad(
        MeshBuffer output,
        VertexData a,
        VertexData b,
        VertexData c,
        VertexData d,
        Vector3f normal,
        float u,
        float v
    )
    {
        Vector3f edgeAB = new Vector3f(b.pos).sub(a.pos);
        Vector3f edgeAC = new Vector3f(c.pos).sub(a.pos);
        Vector3f windingNormal = new Vector3f(edgeAB).cross(edgeAC);

        if (windingNormal.dot(normal) >= 0F)
        {
            output.addVertex(a, u, v, normal);
            output.addVertex(b, u, v, normal);
            output.addVertex(c, u, v, normal);

            output.addVertex(a, u, v, normal);
            output.addVertex(c, u, v, normal);
            output.addVertex(d, u, v, normal);
        }
        else
        {
            output.addVertex(a, u, v, normal);
            output.addVertex(d, u, v, normal);
            output.addVertex(c, u, v, normal);

            output.addVertex(a, u, v, normal);
            output.addVertex(c, u, v, normal);
            output.addVertex(b, u, v, normal);
        }
    }

    private static void copyTriangle(BOBJLoader.CompiledData source, int v0, int v1, int v2, MeshBuffer output)
    {
        copyVertex(source, v0, output);
        copyVertex(source, v1, output);
        copyVertex(source, v2, output);
    }

    private static void copyVertex(BOBJLoader.CompiledData source, int index, MeshBuffer output)
    {
        Vector3f pos = new Vector3f(
            source.posData[index * 3],
            source.posData[index * 3 + 1],
            source.posData[index * 3 + 2]
        );
        Vector3f normal = new Vector3f(
            source.normData[index * 3],
            source.normData[index * 3 + 1],
            source.normData[index * 3 + 2]
        );
        float u = source.texData[index * 2];
        float v = source.texData[index * 2 + 1];

        int[] boneIndices = new int[4];
        float[] weights = new float[4];

        for (int i = 0; i < 4; i++)
        {
            boneIndices[i] = source.boneIndexData[index * 4 + i];
            weights[i] = source.weightData[index * 4 + i];
        }

        output.addVertex(new VertexData(pos, boneIndices, weights), u, v, normal);
    }

    private static VertexData readVertex(BOBJLoader.CompiledData source, int index)
    {
        Vector3f pos = new Vector3f(
            source.posData[index * 3],
            source.posData[index * 3 + 1],
            source.posData[index * 3 + 2]
        );
        int[] boneIndices = new int[4];
        float[] weights = new float[4];

        for (int i = 0; i < 4; i++)
        {
            boneIndices[i] = source.boneIndexData[index * 4 + i];
            weights[i] = source.weightData[index * 4 + i];
        }

        return new VertexData(pos, boneIndices, weights);
    }

    private static VertexData offsetVertex(VertexData source, Vector3f normal, float distance)
    {
        Vector3f pos = new Vector3f(source.pos).fma(distance, normal);
        return new VertexData(pos, source.boneIndices, source.weights);
    }

    private static VertexData bilerpVertex(
        VertexData c00,
        VertexData c10,
        VertexData c11,
        VertexData c01,
        float su,
        float sv
    )
    {
        float w00 = (1F - su) * (1F - sv);
        float w10 = su * (1F - sv);
        float w11 = su * sv;
        float w01 = (1F - su) * sv;

        Vector3f pos = new Vector3f(
            c00.pos.x * w00 + c10.pos.x * w10 + c11.pos.x * w11 + c01.pos.x * w01,
            c00.pos.y * w00 + c10.pos.y * w10 + c11.pos.y * w11 + c01.pos.y * w01,
            c00.pos.z * w00 + c10.pos.z * w10 + c11.pos.z * w11 + c01.pos.z * w01
        );

        Map<Integer, Float> accumulated = new HashMap<>();
        accumulateWeights(accumulated, c00, w00);
        accumulateWeights(accumulated, c10, w10);
        accumulateWeights(accumulated, c11, w11);
        accumulateWeights(accumulated, c01, w01);

        List<Map.Entry<Integer, Float>> sorted = new ArrayList<>(accumulated.entrySet());
        sorted.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));

        int[] boneIndices = new int[] {-1, -1, -1, -1};
        float[] weights = new float[] {-1F, -1F, -1F, -1F};
        int count = Math.min(4, sorted.size());
        float totalWeight = 0F;

        for (int i = 0; i < count; i++)
        {
            totalWeight += sorted.get(i).getValue();
        }

        if (totalWeight > 0F)
        {
            for (int i = 0; i < count; i++)
            {
                Map.Entry<Integer, Float> entry = sorted.get(i);
                boneIndices[i] = entry.getKey();
                weights[i] = entry.getValue() / totalWeight;
            }
        }

        return new VertexData(pos, boneIndices, weights);
    }

    private static void accumulateWeights(Map<Integer, Float> target, VertexData vertex, float factor)
    {
        if (factor <= 0F)
        {
            return;
        }

        for (int i = 0; i < 4; i++)
        {
            int boneIndex = vertex.boneIndices[i];
            float weight = vertex.weights[i];

            if (boneIndex >= 0 && weight > 0F)
            {
                target.merge(boneIndex, weight * factor, Float::sum);
            }
        }
    }

    private record QuadKey(int nx, int ny, int nz, int minU, int maxU, int minV, int maxV)
    {}

    private static final class VertexData
    {
        final Vector3f pos;
        final int[] boneIndices;
        final float[] weights;

        VertexData(Vector3f pos, int[] boneIndices, float[] weights)
        {
            this.pos = pos;
            this.boneIndices = boneIndices;
            this.weights = weights;
        }
    }

    private static final class MeshBuffer
    {
        private int vertexCount = 0;
        private float[] posData = new float[1024 * 3];
        private float[] texData = new float[1024 * 2];
        private float[] normData = new float[1024 * 3];
        private float[] weightData = new float[1024 * 4];
        private int[] boneIndexData = new int[1024 * 4];

        private void ensureCapacity(int requiredVertices)
        {
            int currentCapacity = this.posData.length / 3;

            if (requiredVertices <= currentCapacity)
            {
                return;
            }

            int newCapacity = Math.max(currentCapacity * 2, requiredVertices);
            this.posData = Arrays.copyOf(this.posData, newCapacity * 3);
            this.texData = Arrays.copyOf(this.texData, newCapacity * 2);
            this.normData = Arrays.copyOf(this.normData, newCapacity * 3);
            this.weightData = Arrays.copyOf(this.weightData, newCapacity * 4);
            this.boneIndexData = Arrays.copyOf(this.boneIndexData, newCapacity * 4);
        }

        void addVertex(VertexData vertex, float u, float v, Vector3f normal)
        {
            int index = this.vertexCount;
            this.ensureCapacity(index + 1);

            int p = index * 3;
            this.posData[p] = vertex.pos.x;
            this.posData[p + 1] = vertex.pos.y;
            this.posData[p + 2] = vertex.pos.z;

            this.normData[p] = normal.x;
            this.normData[p + 1] = normal.y;
            this.normData[p + 2] = normal.z;

            int t = index * 2;
            this.texData[t] = u;
            this.texData[t + 1] = v;

            int w = index * 4;
            for (int i = 0; i < 4; i++)
            {
                this.boneIndexData[w + i] = vertex.boneIndices[i];
                this.weightData[w + i] = vertex.weights[i];
            }

            this.vertexCount++;
        }

        BOBJLoader.CompiledData toCompiledData(BOBJLoader.BOBJMesh mesh)
        {
            int[] indices = new int[this.vertexCount];

            for (int i = 0; i < this.vertexCount; i++)
            {
                indices[i] = i;
            }

            return new BOBJLoader.CompiledData(
                Arrays.copyOf(this.posData, this.vertexCount * 3),
                Arrays.copyOf(this.texData, this.vertexCount * 2),
                Arrays.copyOf(this.normData, this.vertexCount * 3),
                Arrays.copyOf(this.weightData, this.vertexCount * 4),
                Arrays.copyOf(this.boneIndexData, this.vertexCount * 4),
                indices,
                mesh
            );
        }
    }
}
