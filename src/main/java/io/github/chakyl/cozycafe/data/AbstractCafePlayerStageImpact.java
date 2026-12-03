package io.github.chakyl.cozycafe.data;

import dev.shadowsoffire.placebo.codec.CodecProvider;
import io.github.chakyl.cozycafe.cafemodifiers.CafeModifierActions;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public sealed interface AbstractCafePlayerStageImpact extends CodecProvider<CafePlayerStageImpact> permits CafePlayerStageImpact {

    String stage();

    CafeModifierActions priceActions();

    TagKey<Item> itemsImpacted();

}