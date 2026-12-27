package io.github.waldas1981.universalhammer.fabric.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.waldas1981.universalhammer.fabric.AbilityPayload;
import io.github.waldas1981.universalhammer.fabric.UniversalHammerMod;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Immutable triangle mesh loaded from the mod's offline GLB conversion step. */
public final class HammerMesh {
    private static final String RESOURCE = "assets/universalhammer/models/hammer_mesh.json";

    private final Bounds bounds;
    private final List<Material> materials;
    private final List<Primitive> primitives;

    private HammerMesh(Bounds bounds, List<Material> materials, List<Primitive> primitives) {
        this.bounds = bounds;
        this.materials = List.copyOf(materials);
        this.primitives = List.copyOf(primitives);
    }

    public static HammerMesh load() throws IOException {
        InputStream stream = HammerMesh.class.getClassLoader().getResourceAsStream(RESOURCE);
        if (stream == null) {
            throw new IOException("Missing generated mesh resource " + RESOURCE);
        }
        try (stream; InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject boundsObject = root.getAsJsonObject("bounds");
            Bounds bounds = new Bounds(
                    vector(boundsObject.getAsJsonArray("min")),
                    vector(boundsObject.getAsJsonArray("max"))
            );
            List<Material> materials = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("materials")) {
                JsonObject object = element.getAsJsonObject();
                materials.add(new Material(
                        object.get("texture").getAsString(),
                        floats(object.getAsJsonArray("color")),
                        object.get("doubleSided").getAsBoolean()
                ));
            }
            List<Primitive> primitives = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("primitives")) {
                JsonObject object = element.getAsJsonObject();
                List<Vertex> vertices = new ArrayList<>();
                for (JsonElement vertexElement : object.getAsJsonArray("vertices")) {
                    JsonArray values = vertexElement.getAsJsonArray();
                    if (values.size() != 8) {
                        throw new IOException("Invalid vertex in " + RESOURCE);
                    }
                    vertices.add(new Vertex(
                            values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat(),
                            values.get(3).getAsFloat(), values.get(4).getAsFloat(), values.get(5).getAsFloat(),
                            values.get(6).getAsFloat(), values.get(7).getAsFloat()
                    ));
                }
                JsonArray indexArray = object.getAsJsonArray("indices");
                int[] indices = new int[indexArray.size()];
                for (int i = 0; i < indices.length; i++) {
                    indices[i] = indexArray.get(i).getAsInt();
                    if (indices[i] < 0 || indices[i] >= vertices.size()) {
                        throw new IOException("Invalid mesh index in " + RESOURCE);
                    }
                }
                primitives.add(new Primitive(object.get("material").getAsInt(), vertices, indices));
            }
            if (primitives.isEmpty() || materials.isEmpty()) {
                throw new IOException("Generated hammer mesh is empty");
            }
            return new HammerMesh(bounds, materials, primitives);
        } catch (RuntimeException exception) {
            throw new IOException("Unable to parse generated hammer mesh", exception);
        }
    }

    private static float[] vector(JsonArray array) throws IOException {
        if (array.size() != 3) {
            throw new IOException("Invalid mesh bounds");
        }
        return new float[]{array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
    }

    private static float[] floats(JsonArray array) throws IOException {
        if (array.size() != 4) {
            throw new IOException("Invalid material color");
        }
        float[] result = new float[4];
        for (int i = 0; i < result.length; i++) {
            result[i] = array.get(i).getAsFloat();
        }
        return result;
    }

    public Bounds bounds() {
        return bounds;
    }

    public List<Material> materials() {
        return materials;
    }

    public List<Primitive> primitives() {
        return primitives;
    }

    /** Selects the normal, Overcharged, or OP texture derived from the GLB atlas. */
    public static String textureName(String baseName, int variant) {
        if (variant == 0 || "white.png".equals(baseName)) {
            return baseName;
        }
        String suffix = switch (variant) {
            case 1 -> "overcharged";
            case 2 -> "admin";
            default -> throw new IllegalArgumentException("Unknown hammer appearance " + variant);
        };
        if (!baseName.endsWith(".png")) {
            throw new IllegalArgumentException("Invalid generated texture name " + baseName);
        }
        return baseName.substring(0, baseName.length() - 4) + "_" + suffix + ".png";
    }

    public static int appearance(int flags) {
        if ((flags & AbilityPayload.FLAG_OPERATOR) != 0) {
            return 2;
        }
        return (flags & AbilityPayload.FLAG_OVERCHARGED) != 0 ? 1 : 0;
    }

    public record Bounds(float[] min, float[] max) {
        public float centerX() {
            return (min[0] + max[0]) * 0.5f;
        }

        public float centerZ() {
            return (min[2] + max[2]) * 0.5f;
        }

        public float height() {
            return Math.max(0.0001f, max[1] - min[1]);
        }
    }

    public record Material(String texture, float[] color, boolean doubleSided) {
    }

    public record Vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v) {
    }

    public record Primitive(int material, List<Vertex> vertices, int[] indices) {
    }
}
