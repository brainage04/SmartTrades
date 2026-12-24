package io.github.brainage04.smarttrades.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/** A button that sends a command. The server's answer clicks, so the button itself is silent. */
public final class CommandButton extends Button.Plain {
    public CommandButton(
            final int x,
            final int y,
            final int width,
            final int height,
            final Component label,
            final Runnable action) {
        super(x, y, width, height, label, _ -> action.run(), DEFAULT_NARRATION);
    }

    @Override
    public void playDownSound(final SoundManager soundManager) {}
}
