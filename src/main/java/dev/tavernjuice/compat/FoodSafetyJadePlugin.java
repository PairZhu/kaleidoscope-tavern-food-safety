package dev.tavernjuice.compat;

import dev.tavernjuice.JuiceData;
import dev.tavernjuice.Shares;
import dev.tavernjuice.block.FluidMachineBlock;
import dev.tavernjuice.block.FluidMachineBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin("tavern_juice_provenance")
public final class FoodSafetyJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(MachineMakers.INSTANCE, FluidMachineBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(MachineMakers.INSTANCE, FluidMachineBlock.class);
    }

    private enum MachineMakers implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(
                "tavern_juice_provenance", "machine_makers");
        private static final String TEXT = "jade.tavern_juice_provenance.";
        private static final String DATA_KEY = ID.toString();
        private static final int SUMMARY_SIZE = 3;

        @Override
        public ResourceLocation getUid() {
            return ID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof FluidMachineBlockEntity machine)) return;

            var tanks = machine.handler(null);
            CompoundTag summaries = new CompoundTag();
            for (int tank = 0; tank < tanks.getTanks(); tank++) {
                var fluid = tanks.getFluidInTank(tank);
                if (fluid.isEmpty()) continue;
                Shares shares = JuiceData.makers(fluid);
                if (shares == null) continue;

                String slot = tank == tanks.getTanks() - 1 ? "output" : "input_" + (tank + 1);
                CompoundTag summary = new CompoundTag();
                Shares topMakers = new Shares(JuiceData.sortedMakers(shares).limit(SUMMARY_SIZE).toList());
                JuiceData.CODEC.encodeStart(NbtOps.INSTANCE, topMakers).result().ifPresent(encoded -> {
                    summary.put("makers", encoded);
                    summary.putBoolean("more", shares.makers().size() > SUMMARY_SIZE);
                    summaries.put(slot, summary);
                });
            }
            if (!summaries.isEmpty()) data.put(DATA_KEY, summaries);
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag summaries = accessor.getServerData().getCompound(DATA_KEY);
            for (String slot : new String[]{"input_1", "input_2", "output"}) {
                if (!summaries.contains(slot)) continue;
                CompoundTag summary = summaries.getCompound(slot);
                JuiceData.CODEC.parse(NbtOps.INSTANCE, summary.get("makers")).result().ifPresent(shares -> {
                    tooltip.add(Component.translatable(TEXT + slot));
                    JuiceData.sortedMakers(shares).forEach(maker -> tooltip.add(JuiceData.makerLine(maker)));
                    if (summary.getBoolean("more")) tooltip.add(Component.literal("…"));
                });
            }
        }
    }
}
