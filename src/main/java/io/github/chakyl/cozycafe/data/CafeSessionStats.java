package io.github.chakyl.cozycafe.data;

import io.github.chakyl.cozycafe.CozyCafe;
import io.github.chakyl.cozycafe.util.QualityFoods;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CafeSessionStats {
    private long totalRevenue;
    private int totalDishesSold;
    private int minecraftDay;
    private String seasonKey = "";
    private final Map<String, DishSaleEntry> dishSales = new LinkedHashMap<>();
    private List<DishSaleEntry> sortedSalesCache;

    public static class DishSaleEntry {
        private final ResourceLocation itemId;
        private final String qualityKey;
        private int quantitySold;
        private long totalRevenue;
        private ItemStack displayStackCache;

        public DishSaleEntry(ResourceLocation itemId, String qualityKey, int quantitySold, long totalRevenue) {
            this.itemId = itemId;
            this.qualityKey = qualityKey == null ? "" : qualityKey;
            this.quantitySold = quantitySold;
            this.totalRevenue = totalRevenue;
        }

        public ResourceLocation getItemId() {
            return this.itemId;
        }

        public String getQualityKey() {
            return this.qualityKey;
        }

        public String getMapKey() {
            return this.itemId.toString() + "|" + this.qualityKey;
        }

        public int getQuantitySold() {
            return this.quantitySold;
        }

        public long getTotalRevenue() {
            return this.totalRevenue;
        }

        public long getAverageUnitPrice() {
            if (this.quantitySold <= 0) return 0;
            return Math.round((double) this.totalRevenue / this.quantitySold);
        }

        public ItemStack createDisplayStack() {
            if (this.displayStackCache != null) {
                return this.displayStackCache;
            }
            Item item = ForgeRegistries.ITEMS.getValue(this.itemId);
            if (item == null || item == Items.AIR) {
                this.displayStackCache = ItemStack.EMPTY;
                return this.displayStackCache;
            }
            ItemStack stack = item.getDefaultInstance();
            if (!this.qualityKey.isEmpty() && CozyCafe.QUALITY_FOOD_INSTALLED) {
                QualityFoods.applyQualityToStack(stack, this.qualityKey);
            }
            this.displayStackCache = stack;
            return stack;
        }

        public void addSale(int price) {
            this.quantitySold += 1;
            this.totalRevenue += Math.max(0, price);
        }

        public DishSaleEntry copy() {
            return new DishSaleEntry(this.itemId, this.qualityKey, this.quantitySold, this.totalRevenue);
        }

        public CompoundTag toNbt() {
            CompoundTag tag = new CompoundTag();
            tag.putString("itemId", this.itemId.toString());
            if (!this.qualityKey.isEmpty()) {
                tag.putString("quality", this.qualityKey);
            }
            tag.putInt("quantitySold", this.quantitySold);
            tag.putLong("totalRevenue", this.totalRevenue);
            return tag;
        }

        public static DishSaleEntry fromNbt(CompoundTag tag) {
            if (!tag.contains("itemId", Tag.TAG_STRING)) {
                return null;
            }
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("itemId"));
            if (id == null) {
                return null;
            }
            String quality = tag.contains("quality", Tag.TAG_STRING) ? tag.getString("quality") : "";
            int qty = Math.max(0, tag.getInt("quantitySold"));
            long rev = Math.max(0L, tag.getLong("totalRevenue"));
            return new DishSaleEntry(id, quality, qty, rev);
        }
    }

    public long getTotalRevenue() {
        return this.totalRevenue;
    }

    public int getTotalDishesSold() {
        return this.totalDishesSold;
    }

    public int getMinecraftDay() {
        return this.minecraftDay;
    }

    public String getSeasonKey() {
        return this.seasonKey;
    }

    public void setDateInfo(int minecraftDay, String seasonKey) {
        this.minecraftDay = Math.max(0, minecraftDay);
        this.seasonKey = seasonKey == null ? "" : seasonKey;
    }

    public List<DishSaleEntry> getDishSalesList() {
        if (this.sortedSalesCache == null) {
            List<DishSaleEntry> list = new ArrayList<>(this.dishSales.values());
            list.sort((a, b) -> Long.compare(b.getTotalRevenue(), a.getTotalRevenue()));
            this.sortedSalesCache = Collections.unmodifiableList(list);
        }
        return this.sortedSalesCache;
    }

    public boolean isEmpty() {
        return this.totalDishesSold == 0 && this.totalRevenue == 0 && this.dishSales.isEmpty();
    }

    public void recordSale(Item item, int finalPrice, String qualityKey) {
        if (item == null || item == Items.AIR) return;
        ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(item);
        if (itemId == null) return;

        String safeQuality = qualityKey == null ? "" : qualityKey;
        String mapKey = itemId.toString() + "|" + safeQuality;
        int safePrice = Math.max(0, finalPrice);
        this.totalDishesSold += 1;
        this.totalRevenue += safePrice;
        this.sortedSalesCache = null;

        DishSaleEntry entry = this.dishSales.get(mapKey);
        if (entry == null) {
            entry = new DishSaleEntry(itemId, safeQuality, 1, safePrice);
            this.dishSales.put(mapKey, entry);
        } else {
            entry.addSale(safePrice);
        }
    }

    public void clear() {
        this.totalRevenue = 0L;
        this.totalDishesSold = 0;
        this.minecraftDay = 0;
        this.seasonKey = "";
        this.dishSales.clear();
        this.sortedSalesCache = null;
    }

    public CafeSessionStats copy() {
        CafeSessionStats clone = new CafeSessionStats();
        clone.totalRevenue = this.totalRevenue;
        clone.totalDishesSold = this.totalDishesSold;
        clone.minecraftDay = this.minecraftDay;
        clone.seasonKey = this.seasonKey;
        for (Map.Entry<String, DishSaleEntry> entry : this.dishSales.entrySet()) {
            clone.dishSales.put(entry.getKey(), entry.getValue().copy());
        }
        return clone;
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("totalRevenue", this.totalRevenue);
        tag.putInt("totalDishesSold", this.totalDishesSold);
        tag.putInt("minecraftDay", this.minecraftDay);
        if (this.seasonKey != null && !this.seasonKey.isEmpty()) {
            tag.putString("seasonKey", this.seasonKey);
        }
        ListTag dishesList = new ListTag();
        for (DishSaleEntry entry : this.dishSales.values()) {
            dishesList.add(entry.toNbt());
        }
        tag.put("dishes", dishesList);
        return tag;
    }

    public static CafeSessionStats fromNbt(CompoundTag tag) {
        CafeSessionStats stats = new CafeSessionStats();
        if (tag == null) {
            return stats;
        }
        stats.totalRevenue = Math.max(0L, tag.getLong("totalRevenue"));
        stats.totalDishesSold = Math.max(0, tag.getInt("totalDishesSold"));
        stats.minecraftDay = Math.max(0, tag.getInt("minecraftDay"));
        if (tag.contains("seasonKey", Tag.TAG_STRING)) {
            stats.seasonKey = tag.getString("seasonKey");
        }
        if (tag.contains("dishes", Tag.TAG_LIST)) {
            ListTag dishesList = tag.getList("dishes", Tag.TAG_COMPOUND);
            for (Tag element : dishesList) {
                if (element instanceof CompoundTag dishTag) {
                    DishSaleEntry entry = DishSaleEntry.fromNbt(dishTag);
                    if (entry != null) {
                        stats.dishSales.put(entry.getMapKey(), entry);
                    }
                }
            }
        }
        return stats;
    }
}
