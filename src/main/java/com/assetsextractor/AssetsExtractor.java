package com.assetsextractor;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = Extractor.MODID, dist = Dist.CLIENT)
public final class AssetsExtractor {
	public AssetsExtractor(IEventBus modBus, ModContainer container) {
		NeoForge.EVENT_BUS.addListener(ExtractorCommand::register);

		Extractor.LOGGER.info("AssetsExtractor {} loaded", container.getModInfo().getVersion());
	}
}
