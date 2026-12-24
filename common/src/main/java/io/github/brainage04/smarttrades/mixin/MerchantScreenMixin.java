package io.github.brainage04.smarttrades.mixin;

import com.mojang.brigadier.CommandDispatcher;
import io.github.brainage04.smarttrades.SmartTrades;
import io.github.brainage04.smarttrades.SmartTradesCommands;
import io.github.brainage04.smarttrades.TradeFilter;
import io.github.brainage04.smarttrades.client.CommandButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin extends AbstractContainerScreen<MerchantMenu> {
    @Shadow private int shopItem;
    @Unique private CommandDispatcher<?> smarttrades$commands;
    @Unique private Button smarttrades$reroll;
    @Unique private Button smarttrades$filter;

    private MerchantScreenMixin(
            final MerchantMenu menu, final Inventory inventory, final Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void init$tail(final CallbackInfo ci) {
        this.smarttrades$reroll =
                this.smarttrades$addButton(
                        "smarttrades.button.reroll",
                        SmartTrades.REROLL_BUTTON_X,
                        () ->
                                this.smarttrades$sendCommand(
                                        String.join(" ", SmartTradesCommands.REROLL_PATH)));
        this.smarttrades$filter =
                this.smarttrades$addButton(
                        "smarttrades.button.filter",
                        SmartTrades.FILTER_BUTTON_X,
                        this::smarttrades$toggleSelectedFilter);
        this.smarttrades$commands = null;
        this.smarttrades$showAvailable();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.smarttrades$showAvailable();
    }

    // The client replaces its dispatcher whenever the server sends a command tree
    // (ClientPacketListener.java:1695).
    @Unique
    private void smarttrades$showAvailable() {
        final ClientPacketListener connection = this.minecraft.getConnection();
        if (connection == null || connection.getCommands() == this.smarttrades$commands) {
            return;
        }
        this.smarttrades$commands = connection.getCommands();
        this.smarttrades$reroll.visible =
                SmartTradesCommands.isAvailable(
                        this.smarttrades$commands, SmartTradesCommands.REROLL_PATH);
        this.smarttrades$filter.visible =
                SmartTradesCommands.isAvailable(
                        this.smarttrades$commands, SmartTradesCommands.FILTER_TOGGLE_PATH);
    }

    @Unique
    private Button smarttrades$addButton(final String label, final int x, final Runnable action) {
        return this.addRenderableWidget(
                new CommandButton(
                        this.leftPos + x,
                        this.topPos + this.imageHeight + SmartTrades.CONTROL_BUTTON_GAP,
                        SmartTrades.CONTROL_BUTTON_WIDTH,
                        SmartTrades.CONTROL_BUTTON_HEIGHT,
                        Component.translatable(label),
                        action));
    }

    @Unique
    private void smarttrades$toggleSelectedFilter() {
        final MerchantOffers offers = this.menu.getOffers();
        if (this.shopItem < 0 || this.shopItem >= offers.size()) {
            return;
        }
        final TradeFilter filter = TradeFilter.fromStack(offers.get(this.shopItem).getResult());
        this.smarttrades$sendCommand(
                String.join(" ", SmartTradesCommands.FILTER_TOGGLE_PATH)
                        + " "
                        + filter.commandArguments());
    }

    @Unique
    private void smarttrades$sendCommand(final String command) {
        if (this.minecraft != null
                && minecraft.player != null
                && minecraft.player.connection != null) {
            minecraft.player.connection.sendCommand(command);
        }
    }
}
