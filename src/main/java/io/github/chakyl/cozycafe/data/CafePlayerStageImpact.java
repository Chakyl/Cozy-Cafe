package io.github.chakyl.cozycafe.data;

import com.google.common.base.Preconditions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.chakyl.cozycafe.cafemodifiers.CafeModifierActions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 *
 */
public record CafePlayerStageImpact(String stage, CafeModifierActions priceActions, TagKey<Item> itemsImpacted) implements AbstractCafePlayerStageImpact {
    public static final Codec<CafePlayerStageImpact> CODEC = RecordCodecBuilder.create(inst -> inst
            .group(
                    Codec.STRING.fieldOf("stage").forGetter(CafePlayerStageImpact::stage),
                    CafeModifierActions.CODEC.fieldOf("price_actions").forGetter(CafePlayerStageImpact::priceActions),
                    TagKey.codec(Registries.ITEM).fieldOf("items_impacted").forGetter(CafePlayerStageImpact::itemsImpacted)
            )
            .apply(inst, CafePlayerStageImpact::new));

    public CafePlayerStageImpact(CafePlayerStageImpact other) {
        this(other.stage, other.priceActions, other.itemsImpacted);
    }

    @Override
    public Codec<? extends CafePlayerStageImpact> getCodec() {
        return CODEC;
    }

    public CafePlayerStageImpact validate(ResourceLocation key) {
        Preconditions.checkNotNull(this.stage, "Missing stage!");
        Preconditions.checkNotNull(this.itemsImpacted, "Missing items impacted!");
        Preconditions.checkNotNull(this.priceActions, "Missing price actions!");
        return this;
    }
}
