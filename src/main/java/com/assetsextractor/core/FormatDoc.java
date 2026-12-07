package com.assetsextractor.core;

/** The text file {@code FORMAT.txt} that goes into every export: says which model format the files are in and how to work with them */
public final class FormatDoc {
	private FormatDoc() {}

	public static String entity(String modVersion, String id, String modelClass, String rendererClass, String modelPath, String texture, boolean textureCopied, LLibraryReader.Result model) {
		final StringBuilder t = new StringBuilder();

		t.append("ASSETSEXTRACTOR EXPORT\n======================\n\n");
		t.append("Exported:  entity ").append(id).append('\n');
		t.append("Exporter:  AssetsExtractor ").append(modVersion).append("\n\n");

		t.append("MODEL FORMAT\n------------\n");
		t.append("Source format:  ").append(LLibraryReader.TYPE).append('\n');
		t.append("  The model of this mob is NOT a normal Minecraft model file. The mod builds it in code, box by box, with LLibrary's\n");
		t.append("  AdvancedModelRenderer.addBox (the old style). There is no .json model in the mod's jar to copy, so AssetsExtractor read the\n");
		t.append("  finished model from the running game and wrote it down as plain data.\n");
		t.append("Model class:    ").append(modelClass).append('\n');
		t.append("Renderer class: ").append(rendererClass).append('\n');
		t.append("File format:    ").append(ModelDocument.FORMAT).append(", version ").append(ModelDocument.VERSION).append(" (JSON)\n");
		t.append("  A tree of parts (bones). Each part has a pivot point, a rotation, boxes (cubes) and child parts. A cube is described like a\n");
		t.append("  vanilla cube: origin, size, inflate, uv (top left corner of its area of the texture, in pixels) and mirror.\n");
		t.append("  Units are pixels (1/16 of a block), +y points down, rotations are in radians.\n\n");

		t.append("CONTENT OF THIS ARCHIVE\n-----------------------\n");
		t.append("pack.mcmeta                 makes this archive a resource pack you can put into resourcepacks/\n");
		t.append(modelPath).append("\n                            the model: ").append(model.partCount).append(" parts, ").append(model.cubeCount).append(" cubes, texture size ")
				.append(model.textureWidth).append('x').append(model.textureHeight).append('\n');

		if (textureCopied)
			t.append(toPath(texture)).append("\n                            the texture of the mob, at the exact place where the game looks for it\n");
		else
			t.append("(no texture)                the texture ").append(texture).append(" could not be read from the loaded resources\n");

		t.append("FORMAT.txt                  this file\nREPORT.txt                  what was found, and warnings\n\n");

		t.append("WHAT YOU CAN CHANGE\n-------------------\n");
		t.append("The texture: edit the PNG (keep its size). This works in any resource pack, without this mod.\n");
		t.append("The model: you can read it, convert it for Blockbench and edit the shapes. Loading an edited model back into the game is NOT\n");
		t.append("done in this version; it is the next step of the project (the edited file at the same path in a pack will replace the shapes).\n\n");
		t.append("Keep in mind for editing:\n");
		t.append(" - The mod's code finds and moves the parts by name (the name is the field of the model class that holds the part). Do not\n");
		t.append("   rename or delete parts. You can change their boxes freely.\n");
		t.append(" - Animations (walking, attacks) are not part of the model: this mod's code moves the parts. They are not exported.\n");
		t.append(" - The pose written in the file is the rest pose. current_pivot / current_rotation (only if they differ) is the pose at the\n");
		t.append("   moment of the export.\n");

		if (!model.unnamed.isEmpty())
			t.append(" - ").append(model.unnamed.size()).append(" part(s) are not held by any field of the model class and got generated names (")
					.append(String.join(", ", model.unnamed)).append("). The mod's code may not use them.\n");

		if (model.inexactCubes > 0)
			t.append(" - ").append(model.inexactCubes).append(" cube(s) do not follow the usual box UV layout. Their real face rectangles are in the file (\"faces\").\n");

		return t.toString();
	}

	/** {@code mod:textures/entity/foo.png -> assets/mod/textures/entity/foo.png} */
	public static String toPath(String location) {
		final int colon = location.indexOf(':');

		return colon < 0 ? "assets/minecraft/" + location : "assets/" + location.substring(0, colon) + "/" + location.substring(colon + 1);
	}
}
