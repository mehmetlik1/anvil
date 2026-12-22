package dev.anvilscribble;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Eşya bilgi kutusu görünümünde çerçeve. Yazısı varsa ortasında gösterir. */
public final class AnvilFrame extends AbstractWidget {
	public AnvilFrame(int x, int y, int width, int height, Component text) {
		super(x, y, width, height, text);
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		Font font = Minecraft.getInstance().font;
		int textWidth = font.width(getMessage());

		// Uzun adlarda kutu iki yana genişler.
		int w = Math.max(this.width, textWidth + 12);
		int x = getX() - (w - this.width) / 2;
		int y = getY();

		graphics.fill(x, y, x + w, y + this.height, 0xE8100818);
		graphics.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF8A4FE0);
		graphics.fill(x + 1, y + this.height - 2, x + w - 1, y + this.height - 1, 0xFF3B1C78);
		graphics.fill(x + 1, y + 2, x + 2, y + this.height - 2, 0xFF6233B0);
		graphics.fill(x + w - 2, y + 2, x + w - 1, y + this.height - 2, 0xFF6233B0);

		if (textWidth > 0) {
			graphics.text(font, getMessage(), x + (w - textWidth) / 2, y + (this.height - 8) / 2, 0xFFFFFFFF, true);
		}
	}

	// Arka plan tıklamaları yakalamasın.
	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		return false;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return false;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
