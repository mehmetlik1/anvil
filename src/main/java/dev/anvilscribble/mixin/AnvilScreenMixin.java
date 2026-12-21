package dev.anvilscribble.mixin;

import dev.anvilscribble.Codes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.network.chat.Component;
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

		for (int i = 0; i < 16; i++) {
			Component label = Component.literal("■").withColor(Codes.COLORS[i]);
			anvilscribble$button(label, "&" + Codes.COLOR_CODES.charAt(i), x + (i % 4) * 16, y + (i / 4) * 16);
		}

		String[] labels = {"B", "I", "U", "S", "?", "R"};
		String[] codes = {"&l", "&o", "&n", "&m", "&k", "&r"};
		for (int i = 0; i < codes.length; i++) {
			anvilscribble$button(Component.literal(labels[i]), codes[i], x + (i % 4) * 16, y + 68 + (i / 4) * 16);
		}
	}

	@Unique
	private void anvilscribble$button(Component label, String code, int x, int y) {
		Button button = Button.builder(label, b -> {
			String selected = this.name.getHighlighted();
			this.name.insertText(selected.isEmpty() ? code : code + selected + "&r");
		}).bounds(x, y, 15, 15).build();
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
