package com.mcatg.compat;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.Logger;

@Mod(modid = MCACompatMod.MODID, name = MCACompatMod.NAME, version = MCACompatMod.VERSION, dependencies = "required-after:mca;required-after:techguns")
public class MCACompatMod {
    public static final String MODID = "mcatg_compat";
    public static final String NAME = "MCA Techguns Compatibility";
    public static final String VERSION = "1.0.0";
    
    public static Logger logger;
    
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        logger = event.getModLog();
        logger.info("MCA Techguns Compatibility mod loaded!");
    }
}