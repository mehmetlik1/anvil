package dev.anvilscribble.mixin;

import dev.anvilscribble.Codes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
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

	@Unique private final List<Button> anvilscribble$buttons = new ArrayList<>();

	private AnvilScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "subInit", at = @At("TAIL"))
	private void anvilscribble$addToolbar(CallbackInfo ci) {
		this.anvilscribble$buttons.clear();
		this.name.setMaxLength(200);

		// Örs arayüzü 176x166; araç çubuğu sağında durur.
		int x = (this.width + 176) / 2 + 4;
		int y = (this.height - 166) / 2;

		String[] colorNames = {
			"Siyah", "Koyu mavi", "Koyu yeşil", "Koyu turkuaz", "Koyu kırmızı", "Mor", "Altın", "Gri",
			"Koyu gri", "Mavi", "Yeşil", "Turkuaz", "Kırmızı", "Pembe", "Sarı", "Beyaz"
		};
		for (int i = 0; i < 16; i++) {
			Component label = Component.literal("■").withColor(Codes.COLORS[i]);
			anvilscribble$button(label, colorNames[i], "&" + Codes.COLOR_CODES.charAt(i),
					x + (i % 4) * 18, y + (i / 4) * 16, 17);
		}

		Component[] labels = {
			Component.literal("Kalın").withStyle(Style.EMPTY.withBold(true)),
			Component.literal("İtalik").withStyle(Style.EMPTY.withItalic(true)),
			Component.literal("Altı çizili").withStyle(Style.EMPTY.withUnderlined(true)),
			Component.literal("Üstü çizili").withStyle(Style.EMPTY.withStrikethrough(true)),
			Component.literal("Karışık"),
			Component.literal("Sıfırla")
		};
		String[] tips = {
			"Yazıyı kalın yapar", "Yazıyı eğik yapar", "Yazının altını çizer",
			"Yazının üstünü çizer", "Harfleri sürekli değiştirir", "Rengi ve stilleri kaldırır"
		};
		String[] codes = {"&l", "&o", "&n", "&m", "&k", "&r"};
		for (int i = 0; i < codes.length; i++) {
			anvilscribble$button(labels[i], tips[i], codes[i], x, y + 68 + i * 16, 71);
		}
	}

	@Unique
	private void anvilscribble$button(Component label, String tip, String code, int x, int y, int width) {
		Button button = Button.builder(label, b -> {
			String selected = this.name.getHighlighted();
			this.name.insertText(selected.isEmpty() ? code : code + selected + "&r");
		}).bounds(x, y, width, 15).tooltip(Tooltip.create(Component.literal(tip))).build();
		this.anvilscribble$buttons.add(button);
		this.addRenderableWidget(button);
	}

	// Düğmeye tıklayınca odak yazı kutusunda kalsın.
	@Override
	public void setFocused(GuiEventListener listener) {
		super.setFocused(this.anvilscribble$buttons.contains(listener) ? this.name : listener);
	}

	// Örse konan eşyanın mevcut biçimi kutuda kod olarak görünsün.
	@Redirect(method = "slotChanged", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/chat/Component;getString()Ljava/lang/String;"))
	private String anvilscribble$prefill(Component current) {
		return Codes.encode(current);
	}
}
