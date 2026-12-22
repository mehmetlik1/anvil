package dev.anvilscribble;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Renk çemberi ve yanında parlaklık çubuğu. */
public final class ColorWheel extends AbstractWidget {
	private static final int SIZE = 52;
	private final IntConsumer onPick;
	private float hue;
	private float saturation;
	private float value = 1;

	public ColorWheel(int x, int y, IntConsumer onPick) {
		super(x, y, SIZE + 14, SIZE, Component.literal("Renk çemberi"));
		this.onPick = onPick;
	}

	/** Kutuya yazılan kodu çember üzerinde gösterir. */
	public void setColor(int color) {
		if (color == rgb(this.hue, this.saturation, this.value)) return;
		float r = ((color >> 16) & 255) / 255f;
		float g = ((color >> 8) & 255) / 255f;
		float b = (color & 255) / 255f;
		float max = Math.max(r, Math.max(g, b));
		float range = max - Math.min(r, Math.min(g, b));

		float h = 0;
		if (range > 0) {
			if (max == r) h = (g - b) / range;
			else if (max == g) h = (b - r) / range + 2;
			else h = (r - g) / range + 4;
		}
		this.hue = (h / 6 + 1) % 1;
		this.saturation = max == 0 ? 0 : range / max;
		this.value = max;
	}

	/** Rengi çember üzerinde döndürür (turn: 0.5 = karşıt renk). */
	public static int rotate(int color, float turn) {
		ColorWheel temp = new ColorWheel(0, 0, rgb -> {});
		temp.value = -1;
		temp.setColor(color);
		return rgb((temp.hue + turn + 1) % 1, temp.saturation, temp.value);
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		float radius = SIZE / 2f;
		for (int py = 0; py < SIZE; py += 2) {
			for (int px = 0; px < SIZE; px += 2) {
				float dx = px + 1 - radius;
				float dy = py + 1 - radius;
				float distance = (float) Math.sqrt(dx * dx + dy * dy);
				if (distance > radius) continue;
				int rgb = rgb(angle(dx, dy), distance / radius, this.value);
				graphics.fill(getX() + px, getY() + py, getX() + px + 2, getY() + py + 2, 0xFF000000 | rgb);
			}
		}

		// Parlaklık çubuğu: üstte açık, altta koyu.
		int barX = getX() + SIZE + 4;
		for (int py = 0; py < SIZE; py += 2) {
			int rgb = rgb(this.hue, this.saturation, 1 - py / (float) (SIZE - 2));
			graphics.fill(barX, getY() + py, barX + 10, getY() + py + 2, 0xFF000000 | rgb);
		}

		// Seçili noktanın işaretleri
		int markX = getX() + Math.round(radius + (float) Math.cos(this.hue * Math.PI * 2) * this.saturation * (radius - 2));
		int markY = getY() + Math.round(radius + (float) Math.sin(this.hue * Math.PI * 2) * this.saturation * (radius - 2));
		graphics.fill(markX - 2, markY - 2, markX + 2, markY + 2, 0xFF000000);
		graphics.fill(markX - 1, markY - 1, markX + 1, markY + 1, 0xFFFFFFFF);
		int barY = getY() + Math.round((1 - this.value) * (SIZE - 2));
		graphics.fill(barX - 1, barY, barX + 11, barY + 2, 0xFFFFFFFF);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		float radius = SIZE / 2f;
		float dx = (float) event.x() - getX() - radius;
		float dy = (float) event.y() - getY() - radius;

		if (event.x() >= getX() + SIZE + 2) {
			this.value = Math.clamp(1 - (float) (event.y() - getY()) / (SIZE - 2), 0f, 1f);
		} else {
			float distance = (float) Math.sqrt(dx * dx + dy * dy);
			if (distance > radius) return;
			this.hue = angle(dx, dy);
			this.saturation = distance / radius;
		}
		this.onPick.accept(rgb(this.hue, this.saturation, this.value));
	}

	private static float angle(float dx, float dy) {
		float turn = (float) (Math.atan2(dy, dx) / (Math.PI * 2));
		return turn < 0 ? turn + 1 : turn;
	}

	private static int rgb(float hue, float saturation, float value) {
		int result = 0;
		int[] offsets = {5, 3, 1};
		for (int offset : offsets) {
			float k = (offset + hue * 6) % 6;
			float channel = value - value * saturation * Math.clamp(Math.min(k, 4 - k), 0f, 1f);
			result = (result << 8) | Math.round(channel * 255);
		}
		return result;
	}

	@Override
	public boolean shouldTakeFocusAfterInteraction() {
		return false;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
