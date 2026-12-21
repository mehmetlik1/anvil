package dev.anvilscribble.mixin;

import dev.anvilscribble.Codes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.StringUtil;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin {
	@Shadow private String itemName;

	// Kodlar 50 karakter sınırına sayılmasın.
	@Inject(method = "validateName", at = @At("HEAD"), cancellable = true)
	private static void anvilscribble$validate(String name, CallbackInfoReturnable<String> cir) {
		String filtered = StringUtil.filterText(name);
		boolean ok = filtered.length() <= 1200 && Codes.decode(filtered).getString().length() <= 50;
		cir.setReturnValue(ok ? filtered : null);
	}

	@Redirect(method = {"createResult", "setItemName"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
	private MutableComponent anvilscribble$format(String name) {
		return Codes.decode(name);
	}

	// Ad değişmediyse biçim silinmesin ve ücret alınmasın.
	@Redirect(method = "createResult", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/chat/Component;getString()Ljava/lang/String;"))
	private String anvilscribble$compare(Component current) {
		String plain = current.getString();
		return plain.equals(this.itemName) ? plain : Codes.encode(current);
	}
}
