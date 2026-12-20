package com.resourcecontracts;

import com.resourcecontracts.common.CommonProxy;
import com.resourcecontracts.common.ContractEvents;
import com.resourcecontracts.common.ContractsConfig;
import com.resourcecontracts.common.CommandContracts;
import com.resourcecontracts.common.resource.ResourceConfig;
import com.resourcecontracts.gui.GuiHandler;
import com.resourcecontracts.network.PacketHandler;
import com.resourcecontracts.registry.TileContractDesk;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;

@Mod(modid = Reference.MODID, name = Reference.NAME, version = Reference.VERSION,
        acceptedMinecraftVersions = "[1.12.2]")
public class ResourceContracts {
    public static final Logger LOGGER = LogManager.getLogger(Reference.MODID);

    @Mod.Instance(Reference.MODID)
    public static ResourceContracts instance;

    @SidedProxy(clientSide = "com.resourcecontracts.client.ClientProxy",
            serverSide = "com.resourcecontracts.common.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        File dir = new File(e.getModConfigurationDirectory(), Reference.MODID);
        dir.mkdirs();
        ContractsConfig.init(new File(dir, "resourcecontracts.cfg"));
        ResourceConfig.init(new File(dir, "resources.json"));
        PacketHandler.init();
        GameRegistry.registerTileEntity(TileContractDesk.class, new ResourceLocation(Reference.MODID, "contract_desk"));
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        NetworkRegistry.INSTANCE.registerGuiHandler(instance, new GuiHandler());
        MinecraftForge.EVENT_BUS.register(new ContractEvents());
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent e) {
        e.registerServerCommand(new CommandContracts());
    }
}
