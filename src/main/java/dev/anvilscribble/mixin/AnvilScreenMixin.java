package dev.anvilscribble.mixin;

import dev.anvilscribble.AnvilFrame;
import dev.anvilscribble.Codes;
import dev.anvilscribble.ColorWheel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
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
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin extends Screen {
	@Shadow private EditBox name;

	@Unique private static final int anvilscribble$MAX = 1200;
	@Unique private static boolean anvilscribble$hidden;
	@Unique private static int anvilscribble$tab;
	@Unique private static int anvilscribble$slot;
	@Unique private static int anvilscribble$custom = 0xFF8800;
	@Unique private static final String[] anvilscribble$stops = {"#FF0000", "#FFFF00", ""};

	@Unique private final List<AbstractWidget> anvilscribble$panel = new ArrayList<>();
	@Unique private final List<String> anvilscribble$favorites = new ArrayList<>();
	@Unique private final List<String> anvilscribble$themes = new ArrayList<>();
	@Unique private final Deque<String> anvilscribble$history = new ArrayDeque<>();
	@Unique private AnvilFrame anvilscribble$preview;
	@Unique private int anvilscribble$page;

	private AnvilScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "subInit", at = @At("TAIL"))
	private void anvilscribble$init(CallbackInfo ci) {
		this.anvilscribble$panel.clear();
		this.name.setMaxLength(anvilscribble$MAX);
		anvilscribble$load("anvilscribble-favoriler.txt", this.anvilscribble$favorites);
		anvilscribble$load("anvilscribble-temalar.txt", this.anvilscribble$themes);

		int left = (this.width - 176) / 2;
		int y = (this.height - 166) / 2;

		this.anvilscribble$preview = new AnvilFrame(left, y - 21, 176, 17, Component.literal("Önizleme"));
		this.addRenderableWidget(this.anvilscribble$preview);
		this.addRenderableWidget(anvilscribble$button(Component.literal("Araçlar"), "Gizle / göster", () -> {
			anvilscribble$hidden = !anvilscribble$hidden;
			anvilscribble$rebuild();
		}, left + 180, y - 20, 52));

		anvilscribble$rebuild();
		anvilscribble$updatePreview(this.name.getValue());
	}

	@Unique
	private Button anvilscribble$button(Component label, String tip, Runnable action, int x, int y, int width) {
		return Button.builder(label, b -> action.run())
				.bounds(x, y, width, 15).tooltip(Tooltip.create(Component.literal(tip))).build();
	}

	@Unique
	private void anvilscribble$add(String label, String tip, Runnable action, int x, int y, int width) {
		anvilscribble$add(Component.literal(label), tip, action, x, y, width);
	}

	@Unique
	private void anvilscribble$add(Component label, String tip, Runnable action, int x, int y, int width) {
		Button button = anvilscribble$button(label, tip, action, x, y, width);
		this.addRenderableWidget(button);
		this.anvilscribble$panel.add(button);
	}

	@Unique
	private EditBox anvilscribble$box(String value, int max, int x, int y, int width) {
		EditBox box = new EditBox(this.font, x, y, width, 15, Component.literal("Kutu"));
		box.setMaxLength(max);
		box.setValue(value);
		this.addRenderableWidget(box);
		this.anvilscribble$panel.add(box);
		return box;
	}

	@Unique
	private void anvilscribble$rebuild() {
		this.setFocused(this.name);
		for (AbstractWidget widget : this.anvilscribble$panel) this.removeWidget(widget);
		this.anvilscribble$panel.clear();
		if (anvilscribble$hidden) return;

		int left = (this.width - 176) / 2;
		int x = left + 180;
		int y = (this.height - 166) / 2;

		// Arka planlar önce eklenir ki düğmeler üstte çizilsin.
		anvilscribble$background(x - 3, y - 3, 114, 177);
		anvilscribble$background(left - 66, y - 3, 66, 78);
		anvilscribble$background(left - 3, y + 167, 181, 37);

		anvilscribble$extras(left - 63, y);

		// Stil düğmeleri örsün altında, her sekmede görünür.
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
			anvilscribble$add(labels[i], "Shift: tüm ad", () -> anvilscribble$format(code),
					left + (i % 3) * 59, y + 170 + (i / 3) * 16, 58);
		}

		String[] tabs = {"Renk", "Geçiş", "Tema", "Favori", "Simge"};
		for (int i = 0; i < tabs.length; i++) {
			int tab = i;
			Component label = anvilscribble$tab == i
					? Component.literal(tabs[i]).withColor(0xFFFF55) : Component.literal(tabs[i]);
			anvilscribble$add(label, tabs[i] + " sekmesi", () -> {
				anvilscribble$tab = tab;
				this.anvilscribble$page = 0;
				anvilscribble$rebuild();
			}, x + (i % 3) * 36, y + (i / 3) * 16, 36);
		}

		if (anvilscribble$tab == 0) anvilscribble$colorTab(x, y + 34);
		else if (anvilscribble$tab == 1) anvilscribble$gradientTab(x, y + 34);
		else if (anvilscribble$tab == 2) anvilscribble$themeTab(x, y + 34);
		else if (anvilscribble$tab == 3) anvilscribble$favoriteTab(x, y + 34);
		else anvilscribble$symbolTab(x, y + 34);

		anvilscribble$add("Geri al", "Son düğme işlemini geri alır", () -> {
			if (anvilscribble$ready() && !this.anvilscribble$history.isEmpty()) {
				this.name.setValue(this.anvilscribble$history.pop());
			}
		}, x, y + 156, 108);
	}

	@Unique
	private List<String> anvilscribble$allThemes() {
		List<String> all = new ArrayList<>(List.of(
				"Turuncu-Mor;#FF8800;#AA00FF;", "Ateş;#FF0000;#FF8800;#FFFF00", "Buz;#FFFFFF;#00AAFF;", "Zümrüt;#00AA00;#AAFFAA;",
				"Okyanus;#0033AA;#00AAFF;#00FFCC", "Şeker;#FF55AA;#FFFFFF;#55DDFF",
				"Altın;#AA7700;#FFEE55;#FFAA00", "Galaksi;#3300AA;#AA00FF;#FF55CC",
				"Lav;#770000;#FF2200;#FFAA00", "Orman;#004400;#22AA22;#CCFF66",
				"Gece;#222277;#3355AA;#AAAAFF", "Zehir;#33FF00;#AAFF00;#7700AA",
				"Gökyüzü;#3399FF;#99DDFF;#FFFFFF", "Gül;#990033;#FF3366;#FFBBCC",
				"Menekşe;#440088;#8844DD;#DDBBFF", "Nane;#00AA77;#66FFCC;#EEFFF8",
				"Bakır;#7A3B10;#C86F32;#FFC08A", "Gümüş;#777788;#FFFFFF;#9999AA",
				"Kan;#FF2222;#660000;", "Kutup;#00FFAA;#00CCFF;#AA66FF",
				"Neon;#FF00CC;#00FFFF;#CCFF00", "Karpuz;#22AA33;#FFFFFF;#FF3355",
				"Sonbahar;#AA3300;#FF9900;#886600", "Gri;#FFFFFF;#333333;",
				"Şafak;#FF5E62;#FF9966;#FFE29F", "Alacakaranlık;#2C3E70;#7B4397;#DC2430",
				"Sakura;#FF9EC4;#FFD6E7;#FF77AA", "Lavanta;#9D7BD8;#C9B6F2;#F1EAFF",
				"Turkuaz;#006D77;#00C2C7;#B8FFF9", "Zeytin;#556B2F;#8FAE3C;#D9E68C",
				"Kiraz;#8B0028;#E0115F;#FF8FAB", "Limon;#FFF200;#D4FF00;#88DD00",
				"Portakal;#FF6A00;#FF9E2C;#FFD27F", "Mango;#FFB000;#FF7A30;#FF3D68",
				"Çilek;#D7263D;#FF5C77;#FFC2CC", "Üzüm;#4B1D6B;#8E3FA8;#C77DDB",
				"Yaban Mersini;#1E2A78;#4A5FD1;#A5B4FC", "Karamel;#8A4B14;#D2903C;#F6D39A",
				"Kahve;#3B2414;#7A5230;#C9A27E", "Vanilya;#FFF3C4;#FFE8D6;#FFD9A0",
				"Pamuk Şeker;#FFB3E6;#B3E5FF;#E0BBFF", "Sakız;#FF66C4;#FF99DD;#66E0FF",
				"Denizkızı;#00C9A7;#4D8DFF;#B967FF", "Mercan;#FF6F61;#FF9A8B;#FFD3B6",
				"Safir;#082567;#0F52BA;#6FA8FF", "Yakut;#4A0010;#9B111E;#FF4466",
				"Ametist;#5A2A82;#9966CC;#E3C8FF", "Elmas;#B9F2FF;#FFFFFF;#7DE2FF",
				"Netherit;#3A3538;#6B5E66;#A89BA3", "Redstone;#5A0000;#FF0000;#FF6B4A",
				"Lapis;#102A71;#2657C4;#7FA3F0", "Prizmarin;#2E6F69;#63B5A4;#B5F2E0",
				"Ender;#0B3D35;#1F9E89;#C46BE8", "Nether;#4D0A0A;#A32A1F;#FF8A3D",
				"End;#3B2A57;#A58AC9;#EEF6B4", "Warden;#05222B;#0E6B75;#39E6E6",
				"Creeper;#0F7A1F;#5FD35F;#1A3D1A", "Sculk;#031B22;#0A4A57;#29DFEB",
				"Ejderha;#1A0033;#7A00CC;#FF33FF", "Anka;#FF0000;#FF8C00;#FFF380",
				"Fırtına;#37474F;#78909C;#CFD8DC", "Şimşek;#FFF700;#FFFFFF;#4DC3FF",
				"Yağmur;#44607A;#7BA7C9;#CDE8F6", "Bahar;#77DD55;#FFEE88;#FF99BB",
				"Yaz;#00C6FF;#FFE000;#FF7E00", "Kış;#E8F6FF;#9CCBEB;#4A7FB5",
				"Ay;#8E9BB5;#E6E9F2;#FFF6D5", "Güneş;#FFF9B0;#FFC300;#FF5700",
				"Uzay;#0B0C2A;#3A2E78;#8F6BD9", "Retro;#F9C80E;#F86624;#662E9B",
				"Siberpunk;#FCEE09;#00F0FF;#FF003C", "Bayrak;#E30A17;#FFFFFF;#E30A17"));
		all.addAll(this.anvilscribble$themes);
		return all;
	}

	@Unique
	private void anvilscribble$background(int x, int y, int width, int height) {
		AnvilFrame frame = new AnvilFrame(x, y, width, height, Component.empty());
		this.addRenderableWidget(frame);
		this.anvilscribble$panel.add(frame);
	}

	@Unique
	private void anvilscribble$extras(int x, int y) {
		anvilscribble$add("Rastgele", "Rastgele bir tema uygular", () -> {
			if (!anvilscribble$ready() || this.name.getValue().isBlank()) return;
			anvilscribble$randomTheme();
			anvilscribble$sound(1.0f);
			anvilscribble$rebuild();
		}, x, y, 60);
		anvilscribble$add("Sürpriz", "Rastgele tema, çerçeve ve stil", this::anvilscribble$surprise, x, y + 18, 60);
		anvilscribble$add("Çerçeve", "Sırayla: ★ ⚔ ❤ ✦ ♛ ve çerçevesiz", this::anvilscribble$frame, x, y + 36, 60);

		List<String> settings = new ArrayList<>();
		anvilscribble$load("anvilscribble-ayarlar.txt", settings);
		boolean muted = settings.contains("sessiz");
		anvilscribble$add(muted ? "Ses: Kapalı" : "Ses: Açık", "Mod seslerini aç / kapat", () -> {
			anvilscribble$save("anvilscribble-ayarlar.txt", muted ? List.of() : List.of("sessiz"));
			anvilscribble$rebuild();
		}, x, y + 54, 60);
	}

	@Unique
	private static void anvilscribble$sound(float pitch) {
		List<String> settings = new ArrayList<>();
		anvilscribble$load("anvilscribble-ayarlar.txt", settings);
		if (!settings.contains("sessiz")) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, pitch, 1.0f));
		}
	}

	@Unique
	private void anvilscribble$randomTheme() {
		List<String> all = anvilscribble$allThemes();
		String[] parts = all.get((int) (Math.random() * all.size())).split(";", -1);
		if (parts.length < 4) return;
		System.arraycopy(parts, 1, anvilscribble$stops, 0, 3);
		anvilscribble$gradient();
	}

	@Unique
	private void anvilscribble$frame() {
		if (!anvilscribble$ready() || this.name.getValue().isBlank()) return;
		String frames = "★⚔❤✦♛";
		String codes = "((?:&#[0-9a-fA-F]{6}|&[0-9a-frlomnk])*)";
		String value = this.name.getValue();
		Matcher framed = Pattern.compile("^" + codes + "([" + frames + "]) (.*) " + codes + "\\2$").matcher(value);
		int next = 0;
		if (framed.matches()) {
			next = frames.indexOf(framed.group(2)) + 1;
			value = framed.group(1) + framed.group(3);
		}

		if (next < frames.length()) {
			Matcher start = Pattern.compile("^" + codes).matcher(value);
			String prefix = start.find() ? start.group() : "";
			char symbol = frames.charAt(next);
			value = prefix + symbol + " " + value.substring(prefix.length()) + " " + symbol;
		}
		anvilscribble$replace(value);
	}

	@Unique
	private void anvilscribble$surprise() {
		if (!anvilscribble$ready() || this.name.getValue().isBlank()) return;
		String original = this.name.getValue();
		int before = this.anvilscribble$history.size();

		String plain = Codes.decode(original).getString().replaceAll("^[★⚔❤✦♛] | [★⚔❤✦♛]$", "");
		String frames = "★⚔❤✦♛";
		char symbol = frames.charAt((int) (Math.random() * frames.length()));
		if (plain.length() <= 46) plain = symbol + " " + plain + " " + symbol;
		String[] styles = {"", "&l", "&o"};
		this.name.setValue(styles[(int) (Math.random() * styles.length)] + plain.replace("&", "&&"));
		anvilscribble$randomTheme();

		// Tek "Geri al" ile eski ada dönülsün.
		while (this.anvilscribble$history.size() > before) this.anvilscribble$history.pop();
		this.anvilscribble$history.push(original);
		anvilscribble$sound(1.6f);
		anvilscribble$rebuild();
	}

	@Unique
	private void anvilscribble$colorTab(int x, int y) {
		for (int i = 0; i < 16; i++) {
			String code = "&" + Codes.COLOR_CODES.charAt(i);
			anvilscribble$add(Component.literal("■").withColor(Codes.COLORS[i]), "Shift: tüm ad",
					() -> anvilscribble$format(code), x + (i % 8) * 13 + 2, y + (i / 8) * 15, 13);
		}

		Button apply = anvilscribble$button(Component.literal("■").withColor(anvilscribble$custom),
				"Çemberden seçilen rengi uygular (Shift: tüm ad)",
				() -> anvilscribble$format(String.format(Locale.ROOT, "&#%06X", anvilscribble$custom)),
				x + 70, y + 49, 38);
		this.addRenderableWidget(apply);
		this.anvilscribble$panel.add(apply);
		EditBox hex = anvilscribble$box(String.format(Locale.ROOT, "#%06X", anvilscribble$custom), 7, x, y + 86, 66);
		ColorWheel wheel = anvilscribble$wheel(x, y + 32,
				rgb -> hex.setValue(String.format(Locale.ROOT, "#%06X", rgb)));
		wheel.setColor(anvilscribble$custom);
		float[] turns = {0.5f, 1f / 12, -1f / 12};
		String[] tips = {"Karşıt renk", "Yakın renk", "Yakın renk"};
		Button[] matches = new Button[3];
		for (int i = 0; i < 3; i++) {
			float turn = turns[i];
			matches[i] = anvilscribble$button(
					Component.literal("■").withColor(ColorWheel.rotate(anvilscribble$custom, turn)),
					"Uyumlu: " + tips[i] + " (tıkla: seç)",
					() -> hex.setValue(String.format(Locale.ROOT, "#%06X", ColorWheel.rotate(anvilscribble$custom, turn))),
					x + i * 36, y + 104, 35);
			this.addRenderableWidget(matches[i]);
			this.anvilscribble$panel.add(matches[i]);
		}
		hex.setResponder(value -> {
			int color = anvilscribble$parse(value);
			if (color < 0) return;
			anvilscribble$custom = color;
			for (int i = 0; i < 3; i++) {
				matches[i].setMessage(Component.literal("■").withColor(ColorWheel.rotate(color, turns[i])));
			}
			wheel.setColor(color);
			apply.setMessage(Component.literal("■").withColor(color));
		});
	}

	@Unique
	private ColorWheel anvilscribble$wheel(int x, int y, IntConsumer onPick) {
		ColorWheel wheel = new ColorWheel(x, y, onPick);
		this.addRenderableWidget(wheel);
		this.anvilscribble$panel.add(wheel);
		return wheel;
	}

	@Unique
	private Component anvilscribble$slotLabel(int index) {
		int color = anvilscribble$parse(anvilscribble$stops[index]);
		Component square = color < 0 ? Component.literal("-") : Component.literal("■").withColor(color);
		if (index != anvilscribble$slot) return square;
		return Component.literal("[").append(square).append("]");
	}

	@Unique
	private void anvilscribble$gradientTab(int x, int y) {
		Button[] slots = new Button[3];
		for (int i = 0; i < 3; i++) {
			int index = i;
			slots[i] = anvilscribble$button(anvilscribble$slotLabel(i),
					i == 2 ? "3. renk (Shift: kaldır)" : (i + 1) + ". renk: seç, sonra çembere tıkla", () -> {
				anvilscribble$slot = index;
				if (index == 2 && Minecraft.getInstance().hasShiftDown()) anvilscribble$stops[2] = "";
				anvilscribble$rebuild();
			}, x + i * 36, y, 35);
			this.addRenderableWidget(slots[i]);
			this.anvilscribble$panel.add(slots[i]);
		}
		EditBox hex = anvilscribble$box(anvilscribble$stops[anvilscribble$slot], 7, x + 21, y + 71, 66);
		ColorWheel wheel = anvilscribble$wheel(x + 21, y + 18,
				rgb -> hex.setValue(String.format(Locale.ROOT, "#%06X", rgb)));
		wheel.setColor(Math.max(0, anvilscribble$parse(anvilscribble$stops[anvilscribble$slot])));
		// Seçili kutunun rengine uyan renkler; boşsa ilk renk temel alınır.
		float[] turns = {0.5f, 1f / 12, -1f / 12};
		String[] tips = {"Karşıt renk", "Yakın renk", "Yakın renk"};
		int current = anvilscribble$parse(anvilscribble$stops[anvilscribble$slot]);
		int[] base = {current >= 0 ? current : Math.max(0, anvilscribble$parse(anvilscribble$stops[0]))};
		Button[] matches = new Button[3];
		for (int i = 0; i < 3; i++) {
			float turn = turns[i];
			matches[i] = anvilscribble$button(
					Component.literal("■").withColor(ColorWheel.rotate(base[0], turn)),
					"Uyumlu: " + tips[i] + " (sıradaki kutuya yazar)",
					() -> {
						// Seçili kutu değişmez; sonuç bir sonraki kutuya gider (3'ten sonra 1).
						int next = (anvilscribble$slot + 1) % 3;
						anvilscribble$stops[next] = String.format(Locale.ROOT, "#%06X", ColorWheel.rotate(base[0], turn));
						slots[next].setMessage(anvilscribble$slotLabel(next));
					},
					x + i * 36, y + 105, 35);
			this.addRenderableWidget(matches[i]);
			this.anvilscribble$panel.add(matches[i]);
		}
		hex.setResponder(value -> {
			int color = anvilscribble$parse(value);
			if (color < 0) return;
			anvilscribble$stops[anvilscribble$slot] = String.format(Locale.ROOT, "#%06X", color);
			base[0] = color;
			for (int n = 0; n < 3; n++) {
				matches[n].setMessage(Component.literal("■").withColor(ColorWheel.rotate(color, turns[n])));
			}
			wheel.setColor(color);
			slots[anvilscribble$slot].setMessage(anvilscribble$slotLabel(anvilscribble$slot));
		});
		anvilscribble$add("Uygula", "Seçili renklerle geçiş yapar", this::anvilscribble$gradient, x, y + 88, 53);
		anvilscribble$add("Gökkuşağı", "Her harfi ayrı renge boyar", this::anvilscribble$rainbow, x + 55, y + 88, 53);
	}

	@Unique
	private void anvilscribble$themeTab(int x, int y) {
		// Hazır temalar ve kaydedilenler: ad;renk1;renk2;renk3
		List<String> all = anvilscribble$allThemes();
		List<String> stars = new ArrayList<>();
		anvilscribble$load("anvilscribble-yildizli.txt", stars);
		// Yıldızlılar en başta durur.
		all.sort(Comparator.comparing((String line) -> !stars.contains(line.split(";", -1)[0])));
		this.anvilscribble$page = Math.min(this.anvilscribble$page, (all.size() - 1) / 5);

		for (int row = 0; row < 5; row++) {
			int index = this.anvilscribble$page * 5 + row;
			if (index >= all.size()) break;
			String theme = all.get(index);
			String[] parts = theme.split(";", -1);
			if (parts.length < 4) continue;
			boolean custom = this.anvilscribble$themes.contains(theme);
			boolean starred = stars.contains(parts[0]);
			anvilscribble$add(Component.literal(starred ? "★" : "☆").withColor(starred ? 0xFFDD33 : 0xAAAAAA),
					starred ? "Yıldızı kaldır" : "Yıldızla", () -> {
				if (starred) stars.remove(parts[0]);
				else stars.add(parts[0]);
				anvilscribble$save("anvilscribble-yildizli.txt", stars);
				anvilscribble$rebuild();
			}, x + 95, y + row * 16, 13);
			anvilscribble$add(Component.literal(parts[0]).withColor(Math.max(0, anvilscribble$parse(parts[1]))),
					custom ? "Tıkla: uygula. Shift: sil" : "Hazır tema", () -> {
				if (Minecraft.getInstance().hasShiftDown()) {
					if (custom) {
						this.anvilscribble$themes.remove(theme);
						anvilscribble$save("anvilscribble-temalar.txt", this.anvilscribble$themes);
						anvilscribble$rebuild();
					}
					return;
				}
				System.arraycopy(parts, 1, anvilscribble$stops, 0, 3);
				anvilscribble$rebuild();
				anvilscribble$gradient();
				anvilscribble$sound(1.0f);
			}, x, y + row * 16, 93);
		}
		anvilscribble$pager(x, y + 81, (all.size() - 1) / 5);

		EditBox themeName = anvilscribble$box("Temam", 16, x, y + 98, 60);
		anvilscribble$add("Kaydet", "Geçiş sekmesindeki renkleri bu adla kaydeder", () -> {
			if (anvilscribble$parse(anvilscribble$stops[0]) < 0 || anvilscribble$parse(anvilscribble$stops[1]) < 0) return;
			String title = themeName.getValue().replace(";", "").trim();
			if (title.isEmpty()) return;
			// Aynı adlı tema güncellenir.
			this.anvilscribble$themes.removeIf(line -> line.startsWith(title + ";"));
			this.anvilscribble$themes.add(title + ";" + String.join(";", anvilscribble$stops));
			anvilscribble$save("anvilscribble-temalar.txt", this.anvilscribble$themes);
			anvilscribble$rebuild();
		}, x + 62, y + 98, 46);
	}

	@Unique
	private void anvilscribble$symbolTab(int x, int y) {
		// Her satırda 8 sembol.
		String symbols = "★☆✦✧✪✯✿❀"
				+ "❄☀☁☂☃☄☽⚡"
				+ "⚔⚒⛏⚓⚙⚗⚑☠"
				+ "☢☣♠♣♥♦❤♡"
				+ "♛♚♜♞♝♟☯☮"
				+ "♪♫♬✝✞✚❖∞"
				+ "➤➜←↑→↓✔✘";
		for (int i = 0; i < symbols.length(); i++) {
			String symbol = String.valueOf(symbols.charAt(i));
			anvilscribble$add(symbol, "Ada ekle", () -> {
				if (!anvilscribble$ready()) return;
				this.anvilscribble$history.push(this.name.getValue());
				this.name.insertText(symbol);
			}, x + (i % 8) * 13 + 2, y + (i / 8) * 16, 13);
		}
	}

	@Unique
	private void anvilscribble$favoriteTab(int x, int y) {
		anvilscribble$add("+ Bu adı kaydet", "Kutudaki adı favorilere ekler", () -> {
			String value = this.name.getValue();
			if (value.isBlank() || this.anvilscribble$favorites.contains(value)) return;
			this.anvilscribble$favorites.add(value);
			anvilscribble$save("anvilscribble-favoriler.txt", this.anvilscribble$favorites);
			anvilscribble$rebuild();
		}, x, y, 108);

		int pages = Math.max(0, this.anvilscribble$favorites.size() - 1) / 5;
		this.anvilscribble$page = Math.min(this.anvilscribble$page, pages);
		for (int row = 0; row < 5; row++) {
			int index = this.anvilscribble$page * 5 + row;
			if (index >= this.anvilscribble$favorites.size()) break;
			String favorite = this.anvilscribble$favorites.get(index);
			anvilscribble$add(Codes.decode(favorite), "Tıkla: uygula. Shift: sil", () -> {
				if (Minecraft.getInstance().hasShiftDown()) {
					this.anvilscribble$favorites.remove(favorite);
					anvilscribble$save("anvilscribble-favoriler.txt", this.anvilscribble$favorites);
					anvilscribble$rebuild();
				} else if (anvilscribble$ready()) {
					anvilscribble$replace(favorite);
				}
			}, x, y + 18 + row * 16, 108);
		}
		anvilscribble$pager(x, y + 99, pages);
	}

	@Unique
	private void anvilscribble$pager(int x, int y, int pages) {
		if (pages <= 0) return;
		anvilscribble$add("<", "Sayfa " + (this.anvilscribble$page + 1) + "/" + (pages + 1) + " (Shift: 5 geri)", () -> {
			this.anvilscribble$page = Math.max(0, this.anvilscribble$page - (Minecraft.getInstance().hasShiftDown() ? 5 : 1));
			anvilscribble$rebuild();
		}, x, y, 53);
		anvilscribble$add(">", "Sayfa " + (this.anvilscribble$page + 1) + "/" + (pages + 1) + " (Shift: 5 ileri)", () -> {
			this.anvilscribble$page = Math.min(pages, this.anvilscribble$page + (Minecraft.getInstance().hasShiftDown() ? 5 : 1));
			anvilscribble$rebuild();
		}, x + 55, y, 53);
	}

	@Unique
	private boolean anvilscribble$ready() {
		this.setFocused(this.name);
		return this.name.canConsumeInput();
	}

	@Unique
	private static int anvilscribble$parse(String value) {
		String text = value.replace("#", "");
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
	private void anvilscribble$gradient() {
		if (!anvilscribble$ready()) return;
		List<Integer> colors = new ArrayList<>();
		for (String stop : anvilscribble$stops) {
			int color = anvilscribble$parse(stop);
			if (color >= 0) colors.add(color);
		}
		if (colors.size() < 2) return;
		long count = Codes.decode(this.name.getValue()).getString().codePoints()
				.filter(point -> !Character.isWhitespace(point)).count();

		anvilscribble$colorize(i -> {
			float position = count <= 1 ? 0 : (float) i / (count - 1) * (colors.size() - 1);
			int part = Math.min((int) position, colors.size() - 2);
			float t = position - part;
			int rgb = 0;
			for (int shift = 16; shift >= 0; shift -= 8) {
				int a = (colors.get(part) >> shift) & 255;
				int b = (colors.get(part + 1) >> shift) & 255;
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
	private static void anvilscribble$load(String file, List<String> list) {
		list.clear();
		Path path = FabricLoader.getInstance().getConfigDir().resolve(file);
		try {
			if (Files.exists(path)) list.addAll(Files.readAllLines(path));
		} catch (IOException e) {
			System.err.println(file + " okunamadı: " + e);
		}
	}

	@Unique
	private static void anvilscribble$save(String file, List<String> list) {
		try {
			Files.write(FabricLoader.getInstance().getConfigDir().resolve(file), list);
		} catch (IOException e) {
			System.err.println(file + " kaydedilemedi: " + e);
		}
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
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.getFocused() instanceof EditBox box && box != this.name && !event.isEscape()) {
			box.keyPressed(event);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void setFocused(GuiEventListener listener) {
		GuiEventListener target = listener instanceof Button ? this.name : listener;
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
