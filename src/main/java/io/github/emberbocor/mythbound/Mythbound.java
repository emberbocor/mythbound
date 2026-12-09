package io.github.emberbocor.mythbound;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;

@Mod(Mythbound.MODID)
public class Mythbound {
    public static final String MODID = "mythbound";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Mythbound(IEventBus modEventBus, ModContainer modContainer) {
    }
}
