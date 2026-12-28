package com.modtek.sovereign.client.armor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Vector3f;

import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Leitor do modelo da armadura gerado por {@code tools/BuildSovereignArmor.java}: ossos com caixas retas e
 * um recorte da textura por face. As posições ficam em blocos, com x espelhado em relação ao arquivo e y
 * contado a partir dos pés; é nesse espaço que o metal líquido faz as contas.
 */
public final class ArmorMesh {
    public record Vertex(Vector3f position, float u, float v) {
    }

    /** Cantos na ordem: início, fim da largura, canto oposto, fim da altura. */
    public record Quad(Vertex[] vertices, Vector3f normal) {
    }

    /** {@code pivot} nas coordenadas do arquivo, em pixels. */
    public record Bone(String name, Vector3f pivot, List<List<Quad>> cubes, List<Bone> children) {
    }

    private final Map<String, Bone> bones;

    private ArmorMesh(Map<String, Bone> bones) {
        this.bones = bones;
    }

    public Bone bone(String name) {
        return bones.get(name);
    }

    public Map<String, Bone> bones() {
        return bones;
    }

    public static ArmorMesh parse(Reader reader) {
        JsonObject geometry = JsonParser.parseReader(reader).getAsJsonObject()
                .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        JsonObject description = geometry.getAsJsonObject("description");
        float width = description.get("texture_width").getAsFloat();
        float height = description.get("texture_height").getAsFloat();
        Map<String, Bone> bones = new LinkedHashMap<>();
        for (JsonElement element : geometry.getAsJsonArray("bones")) {
            JsonObject json = element.getAsJsonObject();
            List<List<Quad>> cubes = new ArrayList<>();
            if (json.has("cubes")) {
                for (JsonElement cube : json.getAsJsonArray("cubes")) {
                    cubes.add(cube(cube.getAsJsonObject(), width, height));
                }
            }
            Bone bone = new Bone(json.get("name").getAsString(), vector(json.getAsJsonArray("pivot")), cubes,
                    new ArrayList<>());
            bones.put(bone.name(), bone);
            if (json.has("parent")) {
                bones.get(json.get("parent").getAsString()).children().add(bone);
            }
        }
        return new ArmorMesh(bones);
    }

    private static Vector3f vector(JsonArray array) {
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
    }

    private static List<Quad> cube(JsonObject json, float width, float height) {
        Vector3f origin = vector(json.getAsJsonArray("origin"));
        Vector3f size = vector(json.getAsJsonArray("size"));
        float x0 = -(origin.x + size.x) / 16.0F, y0 = origin.y / 16.0F, z0 = origin.z / 16.0F;
        float x1 = x0 + size.x / 16.0F, y1 = y0 + size.y / 16.0F, z1 = z0 + size.z / 16.0F;
        JsonObject uv = json.getAsJsonObject("uv");
        List<Quad> quads = new ArrayList<>(6);
        add(quads, uv, "west", width, height, new Vector3f(-1, 0, 0),
                new float[][]{{x0, y1, z1}, {x0, y1, z0}, {x0, y0, z0}, {x0, y0, z1}});
        add(quads, uv, "east", width, height, new Vector3f(1, 0, 0),
                new float[][]{{x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}, {x1, y0, z0}});
        add(quads, uv, "north", width, height, new Vector3f(0, 0, -1),
                new float[][]{{x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}, {x0, y0, z0}});
        add(quads, uv, "south", width, height, new Vector3f(0, 0, 1),
                new float[][]{{x1, y1, z1}, {x0, y1, z1}, {x0, y0, z1}, {x1, y0, z1}});
        add(quads, uv, "up", width, height, new Vector3f(0, 1, 0),
                new float[][]{{x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {x0, y1, z0}});
        add(quads, uv, "down", width, height, new Vector3f(0, -1, 0),
                new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}});
        return quads;
    }

    private static void add(List<Quad> quads, JsonObject uv, String face, float width, float height, Vector3f normal,
                            float[][] corners) {
        JsonObject region = uv.getAsJsonObject(face);
        float u0 = region.getAsJsonArray("uv").get(0).getAsFloat() / width;
        float v0 = region.getAsJsonArray("uv").get(1).getAsFloat() / height;
        float u1 = u0 + region.getAsJsonArray("uv_size").get(0).getAsFloat() / width;
        float v1 = v0 + region.getAsJsonArray("uv_size").get(1).getAsFloat() / height;
        // A textura entra espelhada na horizontal, junto com o x das posições
        float[][] coordinates = {{u1, v0}, {u0, v0}, {u0, v1}, {u1, v1}};
        Vertex[] vertices = new Vertex[4];
        for (int i = 0; i < 4; i++) {
            vertices[i] = new Vertex(new Vector3f(corners[i][0], corners[i][1], corners[i][2]),
                    coordinates[i][0], coordinates[i][1]);
        }
        quads.add(new Quad(vertices, normal));
    }
}
