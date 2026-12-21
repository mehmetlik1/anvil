package dev.anvilscribble.mixin;

import dev.anvilscribble.Codes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin extends Screen {
	@Shadow private EditBox name;

	@Unique private static final int anvilscribble$MAX = 1200;
	@Unique private static boolean anvilscribble$hidden;

	@Unique private final List<Button> anvilscribble$buttons = new ArrayList<>();
	@Unique private final List<AbstractWidget> anvilscribble$tools = new ArrayList<>();
	@Unique private final List<String> anvilscribble$favorites = new ArrayList<>();
	@Unique private final Deque<String> anvilscribble$history = new ArrayDeque<>();
	@Unique private Button anvilscribble$preview;
	@Unique private Button anvilscribble$favoriteButton;
	@Unique private EditBox anvilscribble$color1;
	@Unique private EditBox anvilscribble$color2;
	@Unique private int anvilscribble$favoriteIndex;

	private AnvilScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "subInit", at = @At("TAIL"))
	private void anvilscribble$addToolbar(CallbackInfo ci) {
		this.anvilscribble$buttons.clear();
		this.anvilscribble$tools.clear();
		this.name.setMaxLength(anvilscribble$MAX);
		anvilscribble$loadFavorites();

		int left = (this.width - 176) / 2;
		int right = left + 180;
		int side = left - 74;
		int y = (this.height - 166) / 2;

		this.anvilscribble$preview = anvilscribble$add(Component.literal("Önizleme"), "Adın görüneceği hali",
				() -> {}, left, y - 20, 176);

		// Sağ taraf: renkler ve stiller
		String[] colorNames = {
			"Siyah", "Koyu mavi", "Koyu yeşil", "Koyu turkuaz", "Koyu kırmızı", "Mor", "Altın", "Gri",
			"Koyu gri", "Mavi", "Yeşil", "Turkuaz", "Kırmızı", "Pembe", "Sarı", "Beyaz"
		};
		for (int i = 0; i < 16; i++) {
			String code = "&" + Codes.COLOR_CODES.charAt(i);
			anvilscribble$tool(Component.literal("■").withColor(Codes.COLORS[i]), colorNames[i] + " (Shift: tüm ad)",
					() -> anvilscribble$format(code), right + (i % 4) * 18, y + (i / 4) * 16, 17);
		}

		Component[] labels = {
			Component.literal("Kalın").withStyle(Style.EMPTY.withBold(true)),
			Component.literal("İtalik").withStyle(Style.EMPTY.withItalic(true)),
			Component.literal("Altı çizili").withStyle(Style.EMPTY.withUnderlined(true)),
			Component.literal("Üstü çizili").withStyle(Style.EMPTY.withStrikethrough(true)),
			Component.literal("Karışık"),
			Component.literal("Sıfırla")
		};
		String[] codes = {"&l", "&o", "&n", "&m", "&k", "&r"};
		for (int i = 0; i < codes.length; i++) {
			String code = codes[i];
			String tip = i == 5 ? "Biçimi kaldırır (Shift: tüm ad)" : "Shift: tüm ada uygular / kaldırır";
			anvilscribble$tool(labels[i], tip, () -> anvilscribble$format(code), right, y + 68 + i * 16, 71);
		}

		// Sol taraf: efektler, özel renk, favoriler
		anvilscribble$tool(Component.literal("Gökkuşağı"), "Her harfi ayrı renge boyar",
				this::anvilscribble$rainbow, side, y, 71);
		anvilscribble$tool(Component.literal("Geri al"), "Son düğme işlemini geri alır", () -> {
			if (anvilscribble$ready() && !this.anvilscribble$history.isEmpty()) {
				this.name.setValue(this.anvilscribble$history.pop());
			}
		}, side, y + 16, 71);

		anvilscribble$tool(Component.literal("Ateş").withColor(0xFF7700), "Kırmızıdan sarıya",
				() -> anvilscribble$gradient(0xFF0000, 0xFFFF00), side, y + 32, 71);
		anvilscribble$tool(Component.literal("Buz").withColor(0x99DDFF), "Beyazdan maviye",
				() -> anvilscribble$gradient(0xFFFFFF, 0x00AAFF), side, y + 48, 71);
		anvilscribble$tool(Component.literal("Zümrüt").withColor(0x55FF55), "Koyudan açık yeşile",
				() -> anvilscribble$gradient(0x00AA00, 0xAAFFAA), side, y + 64, 71);

		this.anvilscribble$color1 = anvilscribble$colorBox("#FF8800", side, y + 80);
		this.anvilscribble$color2 = anvilscribble$colorBox("#AA00FF", side, y + 96);

		anvilscribble$tool(Component.literal("Özel renk"), "Üstteki kutunun rengini uygular (Shift: tüm ad)", () -> {
			int color = anvilscribble$parse(this.anvilscribble$color1);
			if (color >= 0) anvilscribble$format(String.format(Locale.ROOT, "&#%06X", color));
		}, side, y + 112, 71);
		anvilscribble$tool(Component.literal("Gradyan"), "Birinci renkten ikinciye geçiş", () -> {
			int from = anvilscribble$parse(this.anvilscribble$color1);
			int to = anvilscribble$parse(this.anvilscribble$color2);
			if (from >= 0 && to >= 0) anvilscribble$gradient(from, to);
		}, side, y + 128, 71);

		anvilscribble$tool(Component.literal("+ Favori"), "Bu adı kaydeder", () -> {
			String value = this.name.getValue();
			if (value.isBlank() || this.anvilscribble$favorites.contains(value)) return;
			this.anvilscribble$favorites.add(value);
			this.anvilscribble$favoriteIndex = this.anvilscribble$favorites.size() - 1;
			anvilscribble$saveFavorites();
		}, side, y + 144, 71);
		this.anvilscribble$favoriteButton = anvilscribble$tool(Component.literal("Favori yok"),
				"Tıkla: uygula ve sıradakine geç. Shift: sil", this::anvilscribble$useFavorite, side, y + 160, 71);

		// Alt taraf: semboller
		String[] symbols = {"★", "⚔", "❤", "☠", "⚡", "✦", "☀", "❄"};
		for (int i = 0; i < symbols.length; i++) {
			String symbol = symbols[i];
			anvilscribble$tool(Component.literal(symbol), "Ada ekle", () -> {
				if (!anvilscribble$ready()) return;
				this.anvilscribble$history.push(this.name.getValue());
				this.name.insertText(symbol);
			}, left + i * 22, y + 170, 21);
		}

		anvilscribble$add(Component.literal("Araçlar"), "Araç çubuğunu gizle / göster", () -> {
			anvilscribble$hidden = !anvilscribble$hidden;
			anvilscribble$applyHidden();
		}, right, y - 20, 71);

		anvilscribble$applyHidden();
		anvilscribble$updateFavoriteLabel();
		anvilscribble$updatePreview(this.name.getValue());
	}

	@Unique
	private Button anvilscribble$add(Component label, String tip, Runnable action, int x, int y, int width) {
		Button button = Button.builder(label, b -> action.run())
				.bounds(x, y, width, 15).tooltip(Tooltip.create(Component.literal(tip))).build();
		this.anvilscribble$buttons.add(button);
		this.addRenderableWidget(button);
		return button;
	}

	@Unique
	private Button anvilscribble$tool(Component label, String tip, Runnable action, int x, int y, int width) {
		Button button = anvilscribble$add(label, tip, action, x, y, width);
		this.anvilscribble$tools.add(button);
		return button;
	}

	@Unique
	private EditBox anvilscribble$colorBox(String value, int x, int y) {
		EditBox box = new EditBox(this.font, x, y, 71, 15, Component.literal("Renk kodu"));
		box.setMaxLength(7);
		box.setValue(value);
		this.addRenderableWidget(box);
		this.anvilscribble$tools.add(box);
		return box;
	}

	@Unique
	private void anvilscribble$applyHidden() {
	for (AbstractWidget widget : this.anvilscribble$tools) { this.removeWidget(widget); if (!anvilscribble$hidden) this.addRenderableWidget(widget); }
		if (anvilscribble$hidden) this.setFocused(this.name);
	}

	@Unique
	private boolean anvilscribble$ready() {
		this.setFocused(this.name);
		return this.name.canConsumeInput();
	}

	@Unique
	private static int anvilscribble$parse(EditBox box) {
		String text = box.getValue().replace("#", "");
		return text.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(text, 16) : -1;
	}

	@Unique
	private void anvilscribble$replace(String value) {
		if (value.length() > anvilscribble$MAX) return;
		this.anvilscribble$history.push(this.name.getValue());
		this.name.setValue(value);
	}

	@Unique
	private void anvilscribble$format(String code) {
		if (!anvilscribble$ready()) return;

		if (Minecraft.getInstance().hasShiftDown()) {
			anvilscribble$applyToAll(code);
			return;
		}
		this.anvilscribble$history.push(this.name.getValue());
		String selected = this.name.getHighlighted();
		this.name.insertText(selected.isEmpty() ? code : code + selected + "&r");
	}

	@Unique
	private void anvilscribble$colorize(IntFunction<String> colorFor) {
		String text = this.name.getValue();
		StringBuilder styles = new StringBuilder();
		for (String style : new String[] {"&l", "&o", "&n", "&m", "&k"}) {
			if (text.contains(style)) styles.append(style);
		}

		StringBuilder result = new StringBuilder();
		int index = 0;
		for (int point : Codes.decode(text).getString().codePoints().toArray()) {
			if (!Character.isWhitespace(point)) result.append(colorFor.apply(index++)).append(styles);
			if (point == '&') result.append('&');
			result.appendCodePoint(point);
		}
		anvilscribble$replace(result.toString());
	}

	@Unique
	private void anvilscribble$rainbow() {
		if (!anvilscribble$ready()) return;
		String[] colors = {"&c", "&6", "&e", "&a", "&b", "&9", "&d"};
		anvilscribble$colorize(i -> colors[i % colors.length]);
	}

	@Unique
	private void anvilscribble$gradient(int from, int to) {
		if (!anvilscribble$ready()) return;
		long count = Codes.decode(this.name.getValue()).getString().codePoints()
				.filter(point -> !Character.isWhitespace(point)).count();

		anvilscribble$colorize(i -> {
			float t = count <= 1 ? 0 : (float) i / (count - 1);
			int rgb = 0;
			for (int shift = 16; shift >= 0; shift -= 8) {
				int a = (from >> shift) & 255;
				int b = (to >> shift) & 255;
				rgb |= Math.round(a + (b - a) * t) << shift;
			}
			return String.format(Locale.ROOT, "&#%06X", rgb);
		});
	}

	@Unique
	private void anvilscribble$applyToAll(String code) {
		Pattern pattern = Pattern.compile("&&|&#[0-9a-fA-F]{6}|&[0-9a-frlomnk]");
		String text = this.name.getValue();
		boolean isColor = code.startsWith("&#") || Codes.COLOR_CODES.indexOf(code.charAt(1)) >= 0;
		boolean isReset = code.equals("&r");
		boolean remove = !isColor && pattern.matcher(text).results().anyMatch(m -> m.group().equals(code));

		String result = pattern.matcher(text).replaceAll(match -> {
			String found = match.group();
			if (found.equals("&&")) return found;
			if (isReset) return "";

			boolean foundColor = found.startsWith("&#") || Codes.COLOR_CODES.indexOf(found.charAt(1)) >= 0;
			boolean foundReset = found.equals("&r");

			if (isColor) {
				if (foundColor) return code;
				return foundReset ? found + code : found;
			}
			if (remove) return found.equals(code) ? "" : found;
			return foundColor || foundReset ? found + code : found;
		});

		if (!isReset && !remove) result = code + result;
		anvilscribble$replace(result);
	}

	@Unique
	private static Path anvilscribble$favoriteFile() {
		return FabricLoader.getInstance().getConfigDir().resolve("anvilscribble-favoriler.txt");
	}

	@Unique
	private void anvilscribble$loadFavorites() {
		this.anvilscribble$favorites.clear();
		this.anvilscribble$favoriteIndex = 0;
		try {
			if (Files.exists(anvilscribble$favoriteFile())) {
				this.anvilscribble$favorites.addAll(Files.readAllLines(anvilscribble$favoriteFile()));
			}
		} catch (IOException e) {
			System.err.println("Favoriler okunamadı: " + e);
		}
	}

	@Unique
	private void anvilscribble$saveFavorites() {
		try {
			Files.write(anvilscribble$favoriteFile(), this.anvilscribble$favorites);
		} catch (IOException e) {
			System.err.println("Favoriler kaydedilemedi: " + e);
		}
		anvilscribble$updateFavoriteLabel();
	}

	@Unique
	private void anvilscribble$useFavorite() {
		if (this.anvilscribble$favorites.isEmpty()) return;
		int index = this.anvilscribble$favoriteIndex % this.anvilscribble$favorites.size();

		if (Minecraft.getInstance().hasShiftDown()) {
			this.anvilscribble$favorites.remove(index);
			anvilscribble$saveFavorites();
			return;
		}
		if (!anvilscribble$ready()) return;
		anvilscribble$replace(this.anvilscribble$favorites.get(index));
		this.anvilscribble$favoriteIndex = index + 1;
		anvilscribble$updateFavoriteLabel();
	}

	@Unique
	private void anvilscribble$updateFavoriteLabel() {
		if (this.anvilscribble$favoriteButton == null) return;
		int size = this.anvilscribble$favorites.size();
		this.anvilscribble$favoriteButton.setMessage(size == 0 ? Component.literal("Favori yok")
				: Codes.decode(this.anvilscribble$favorites.get(this.anvilscribble$favoriteIndex % size)));
	}

	@Unique
	private void anvilscribble$updatePreview(String value) {
		if (this.anvilscribble$preview == null) return;
		this.anvilscribble$preview.setMessage(
				value.isEmpty() ? Component.literal("Önizleme") : Codes.decode(value));
	}

	@Inject(method = "onNameChanged", at = @At("HEAD"))
	private void anvilscribble$onChange(String value, CallbackInfo ci) {
		anvilscribble$updatePreview(value);
	}

	// Renk kutusuna yazarken "E" tuşu örsü kapatmasın.
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void anvilscribble$keys(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (this.getFocused() instanceof EditBox box && box != this.name && !event.isEscape()) {
			box.keyPressed(event);
			cir.setReturnValue(true);
		}
	}

	@Override
	public void setFocused(GuiEventListener listener) {
		GuiEventListener target = this.anvilscribble$buttons.contains(listener) ? this.name : listener;
		if (this.name != null) {
			this.name.setCanLoseFocus(target instanceof EditBox && target != this.name);
		}
		super.setFocused(target);
	}

	@Redirect(method = "slotChanged", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/chat/Component;getString()Ljava/lang/String;"))
	private String anvilscribble$prefill(Component current) {
		this.anvilscribble$history.clear();
		return Codes.encode(current);
	}
}
