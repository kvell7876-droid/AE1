package com.assetsextractor.export;

import com.assetsextractor.Extractor;
import com.assetsextractor.core.ExportBundle;
import com.assetsextractor.core.FormatDoc;
import com.assetsextractor.core.LLibraryReader;
import com.assetsextractor.core.ModelDocument;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.Optional;

/** {@code /assetsextractor export entity}: writes the model and the texture of the mob you look at */
public final class EntityExporter {
	private EntityExporter() {}

	/** A failure that is shown to the player: a lang key and its arguments */
	public static final class ExportException extends Exception {
		public final String key;
		public final Object[] args;

		public ExportException(String key, Object... args) {
			super(key);
			this.key = key;
			this.args = args;
		}
	}

	public static final class Result {
		public Path file;
		public String id;
		public String modelType;
		public String modelClass;
		public String texture;
		public boolean textureCopied;
		public int parts;
		public int cubes;
		public int warnings;
	}

	public static Path exportFolder() {
		return FMLPaths.GAMEDIR.get().resolve("assets_extractor").resolve("export");
	}

	public static Result export(Entity target) throws ExportException {
		final Minecraft mc = Minecraft.getInstance();
		final EntityRenderer<?> renderer = mc.getEntityRenderDispatcher().getRenderer(target);
		final Object model = findModel(renderer);
		final ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());

		if (model == null)
			throw new ExportException("assets_extractor.cmd.export.nomodel", typeId.toString(), renderer.getClass().getName());

		if (!LLibraryReader.supports(model))
			throw new ExportException("assets_extractor.cmd.export.unsupported", typeId.toString(), model.getClass().getName());

		final LLibraryReader.Result read = LLibraryReader.read(model);

		Extractor.LOGGER.info("Export of {}: model {}, renderer {}", typeId, model.getClass().getName(), renderer.getClass().getName());
		Extractor.LOGGER.info("Export of {}: {} parts, {} cubes, texture size {}x{}, {} part(s) with generated names, {} box(es) off the UV layout",
				typeId, read.partCount, read.cubeCount, read.textureWidth, read.textureHeight, read.unnamed.size(), read.inexactCubes);

		for (String warning : read.warnings)
			Extractor.LOGGER.warn("Export of {}: {}", typeId, warning);

		if (read.partCount == 0)
			throw new ExportException("assets_extractor.cmd.export.empty", typeId.toString(), model.getClass().getName());

		final ResourceLocation texture = textureOf(renderer, target);
		final ExportBundle bundle = new ExportBundle();
		final String modelPath = "assets/" + typeId.getNamespace() + "/" + Extractor.PACK + "/entity/" + typeId.getPath() + ".json";
		final String version = ModList.get().getModContainerById(Extractor.MODID).map(mod -> mod.getModInfo().getVersion().toString()).orElse("?");
		final String textureText = texture == null ? "(unknown)" : texture.toString();

		bundle.add(modelPath, ModelDocument.build("entity", typeId.toString(), model.getClass().getName(), renderer.getClass().getName(), textureText, read));

		boolean textureCopied = false;

		if (texture != null) {
			textureCopied = copy(bundle, texture);
			copy(bundle, ResourceLocation.fromNamespaceAndPath(texture.getNamespace(), texture.getPath() + ".mcmeta"));
		}

		Extractor.LOGGER.info("Export of {}: texture {} {}", typeId, textureText, textureCopied ? "copied" : "NOT found in the loaded resources");

		bundle.add("pack.mcmeta", "{\n  \"pack\": {\n    \"pack_format\": " + Extractor.PACK_FORMAT + ",\n    \"description\": \"AssetsExtractor export: " + typeId + "\"\n  }\n}\n");
		bundle.add("FORMAT.txt", FormatDoc.entity(version, typeId.toString(), model.getClass().getName(), renderer.getClass().getName(), modelPath, textureText, textureCopied, read));
		bundle.add("REPORT.txt", report(typeId, model, renderer, read, textureText, textureCopied));

		final Path file = exportFolder().resolve(typeId.getNamespace() + "_" + typeId.getPath().replace('/', '_') + "_entity.zip");

		try {
			bundle.writeZip(file);
		}
		catch (IOException ex) {
			throw new ExportException("assets_extractor.cmd.export.failed", String.valueOf(ex.getMessage()));
		}

		final Result result = new Result();

		result.file = file;
		result.id = typeId.toString();
		result.modelType = LLibraryReader.TYPE;
		result.modelClass = model.getClass().getName();
		result.texture = textureText;
		result.textureCopied = textureCopied;
		result.parts = read.partCount;
		result.cubes = read.cubeCount;
		result.warnings = read.warnings.size();

		return result;
	}

	/** The model a renderer draws with: the model of a living entity renderer, else the first model held by a field of the renderer */
	private static Object findModel(EntityRenderer<?> renderer) {
		if (renderer instanceof LivingEntityRenderer<?, ?> living)
			return living.getModel();

		for (Class<?> c = renderer.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
			for (Field field : c.getDeclaredFields()) {
				if (Modifier.isStatic(field.getModifiers()))
					continue;

				try {
					field.setAccessible(true);

					if (field.get(renderer) instanceof Model model)
						return model;
				}
				catch (ReflectiveOperationException | RuntimeException ex) {
					// not readable, try the next field
				}
			}
		}

		return null;
	}

	@SuppressWarnings("unchecked")
	private static ResourceLocation textureOf(EntityRenderer<?> renderer, Entity target) {
		try {
			return ((EntityRenderer<Entity>) renderer).getTextureLocation(target);
		}
		catch (RuntimeException ex) {
			Extractor.LOGGER.warn("The texture of {} could not be asked from {}: {}", target.getType(), renderer.getClass().getName(), ex.toString());

			return null;
		}
	}

	private static boolean copy(ExportBundle bundle, ResourceLocation location) {
		final Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);

		if (resource.isEmpty())
			return false;

		try (InputStream in = resource.get().open()) {
			bundle.add("assets/" + location.getNamespace() + "/" + location.getPath(), in.readAllBytes());

			return true;
		}
		catch (IOException ex) {
			return false;
		}
	}

	private static String report(ResourceLocation id, Object model, EntityRenderer<?> renderer, LLibraryReader.Result read, String texture, boolean textureCopied) {
		final StringBuilder r = new StringBuilder();

		r.append("AssetsExtractor report: entity ").append(id).append("\n\n");
		r.append("Model class:    ").append(model.getClass().getName()).append('\n');
		r.append("Renderer class: ").append(renderer.getClass().getName()).append('\n');
		r.append("Model format:   ").append(LLibraryReader.TYPE).append('\n');
		r.append("Texture:        ").append(texture).append(textureCopied ? " (copied)" : " (NOT found in the loaded resources)").append('\n');
		r.append("Texture size:   ").append(read.textureWidth).append('x').append(read.textureHeight).append('\n');
		r.append("Parts:          ").append(read.partCount).append('\n');
		r.append("Cubes:          ").append(read.cubeCount).append('\n');
		r.append("Cubes off the box UV layout: ").append(read.inexactCubes).append('\n');
		r.append("Parts with generated names:  ").append(read.unnamed.size()).append(read.unnamed.isEmpty() ? "" : " " + read.unnamed).append("\n\n");

		if (read.warnings.isEmpty())
			r.append("No warnings.\n");
		else {
			r.append(read.warnings.size()).append(" warning(s):\n");

			for (String warning : read.warnings)
				r.append(" - ").append(warning).append('\n');
		}

		return r.toString();
	}
}
