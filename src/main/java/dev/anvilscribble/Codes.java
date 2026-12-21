package dev.anvilscribble;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** "&c&lKılıç" <-> biçimli metin. "&&" tek bir & yazar, "&#RRGGBB" özel renktir. */
public final class Codes {
	public static final String COLOR_CODES = "0123456789abcdef";
	public static final int[] COLORS = {
		0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
		0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
	};

	public static MutableComponent decode(String text) {
		MutableComponent out = Component.empty();
		StringBuilder buffer = new StringBuilder();
		Style style = Style.EMPTY;
		boolean formatted = false;

		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c != '&' || i + 1 >= text.length()) {
				buffer.append(c);
				continue;
			}
			char code = text.charAt(i + 1);
			if (code == '&') {
				buffer.append('&');
				i++;
				continue;
			}

			Style next = null;
			int color = COLOR_CODES.indexOf(code);
			int length = 1;
			if (color >= 0) next = Style.EMPTY.withColor(COLORS[color]);
			else if (code == 'l') next = style.withBold(true);
			else if (code == 'o') next = style.withItalic(true);
			else if (code == 'n') next = style.withUnderlined(true);
			else if (code == 'm') next = style.withStrikethrough(true);
			else if (code == 'k') next = style.withObfuscated(true);
			else if (code == 'r') next = Style.EMPTY;
			else if (code == '#' && i + 8 <= text.length() && text.substring(i + 2, i + 8).matches("[0-9a-fA-F]{6}")) {
				next = Style.EMPTY.withColor(Integer.parseInt(text.substring(i + 2, i + 8), 16));
				length = 7;
			}

			if (next == null) {
				buffer.append(c);
				continue;
			}
			flush(out, buffer, style);
			style = next;
			formatted = true;
			i += length;
		}

		// Kod yoksa vanilya davranışı aynen korunur.
		if (!formatted) return Component.literal(buffer.toString());

		flush(out, buffer, style);
		// Örste verilen adlar normalde italik görünür; biçimli adlarda bunu kapat.
		return out.withStyle(Style.EMPTY.withItalic(false));
	}

	private static void flush(MutableComponent out, StringBuilder buffer, Style style) {
		if (buffer.isEmpty()) return;
		out.append(Component.literal(buffer.toString()).withStyle(style));
		buffer.setLength(0);
	}

	public static String encode(Component component) {
		StringBuilder out = new StringBuilder();
		String last = write(component, Style.EMPTY, out, "");
		return out.toString();
	}

	private static String write(Component component, Style parent, StringBuilder out, String last) {
		Style style = component.getStyle().applyTo(parent);
		String text = component.plainCopy().getString();

		if (!text.isEmpty()) {
			StringBuilder codes = new StringBuilder();
			if (style.getColor() != null) {
				int rgb = style.getColor().getValue();
				int index = -1;
				for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == rgb) index = i;
				if (index >= 0) codes.append('&').append(COLOR_CODES.charAt(index));
				else codes.append(String.format(Locale.ROOT, "&#%06X", rgb));
			}
			if (style.isBold()) codes.append("&l");
			if (style.isItalic()) codes.append("&o");
			if (style.isUnderlined()) codes.append("&n");
			if (style.isStrikethrough()) codes.append("&m");
			if (style.isObfuscated()) codes.append("&k");

			String current = codes.toString();
			if (!current.equals(last)) {
				if (!last.isEmpty()) out.append("&r");
				out.append(current);
				last = current;
			}
			out.append(text.replace("&", "&&"));
		}

		for (Component sibling : component.getSiblings()) {
			last = write(sibling, style, out, last);
		}
		return last;
	}

	private Codes() {}
}
