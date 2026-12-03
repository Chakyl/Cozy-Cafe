package io.github.chakyl.cozycafe.data;

import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonElement;
import dev.shadowsoffire.placebo.reload.DynamicRegistry;
import io.github.chakyl.cozycafe.CozyCafe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.HashMap;
import java.util.Map;

import static io.github.chakyl.cozycafe.CozyCafe.loc;

public class CafePlayerStageImpactRegistry extends DynamicRegistry<CafePlayerStageImpact> {
    public static final CafePlayerStageImpactRegistry INSTANCE = new CafePlayerStageImpactRegistry();
    private Map<String, CafePlayerStageImpact> stagesByStage = new HashMap<>();

    public CafePlayerStageImpactRegistry() {
        super(CozyCafe.LOGGER, "cafe_stage", true, false);
    }

    @Override
    protected void registerBuiltinCodecs() {
        this.registerDefaultCodec(loc("cafe_stage"), CafePlayerStageImpact.CODEC);
    }

    @Override
    protected void beginReload(ReloadType type) {
        super.beginReload(type);
        this.stagesByStage = new HashMap<>();
    }

    @Override
    protected void onReload(ReloadType type) {
        super.onReload(type);
        this.stagesByStage = ImmutableMap.copyOf(this.stagesByStage);
    }


    @Override
    public Map<ResourceLocation, JsonElement> prepare(ResourceManager pResourceManager, ProfilerFiller pProfiler) {
        return super.prepare(pResourceManager, pProfiler);
    }

    public CafePlayerStageImpact getForID(String id) {
        if (id == null) return null;
        return this.stagesByStage.get(id);
    }

    @Override
    protected void validateItem(ResourceLocation key, CafePlayerStageImpact stage) {
        stage.validate(key);
        if (this.stagesByStage.containsKey(stage.stage())) {
            String msg = "Attempted to register two stages (%s and %s) with the same stage name: %s!";
            throw new UnsupportedOperationException(String.format(msg, key, this.getKey(this.stagesByStage.get(stage.stage())), stage.stage()));
        }
        this.stagesByStage.put(stage.stage(), stage);
    }

}