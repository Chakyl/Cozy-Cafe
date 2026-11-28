package io.github.chakyl.cozycafe.gui;


import com.mojang.blaze3d.vertex.PoseStack;
import io.github.chakyl.cozycafe.CozyCafe;
import io.github.chakyl.cozycafe.data.CafeMenuItem;
import io.github.chakyl.cozycafe.data.CafeMenuItemRegistry;
import io.github.chakyl.cozycafe.data.CafeSessionStats;
import io.github.chakyl.cozycafe.network.*;
import io.github.chakyl.cozycafe.util.SeasonDateUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.github.chakyl.cozycafe.util.GeneralUtils.formatPrice;


@OnlyIn(Dist.CLIENT)
public class CafeManagerScreen extends AbstractContainerScreen<CafeManagerMenu> {

    private static final ResourceLocation GUI_LOCATION = new ResourceLocation(CozyCafe.MODID, "textures/gui/cafe_manager.png");
    private static final ResourceLocation FINANCE_ICON_LOCATION = ResourceLocation.fromNamespaceAndPath(CozyCafe.MODID, "textures/gui/finance_icon.png");
    private static final ResourceLocation SEASON_ICONS_LOCATION = ResourceLocation.fromNamespaceAndPath(CozyCafe.MODID, "textures/gui/season_icons.png");
    private static final Map<String, ResourceLocation> SEASON_ICON_CACHE = new HashMap<>();
    private static final CafeSessionStats EMPTY_SESSION = new CafeSessionStats();
    private static final int TEXTURE_WIDTH = 256;
    private static final int TEXTURE_HEIGHT = 256;
    private static final int FINANCE_VISIBLE_ROWS = 6;
    private static final int FINANCE_ROW_HEIGHT = 20;

    int scrollOff;
    private int shopItem;
    private boolean isDragging;
    private List<ItemStack> cafeMenu = new ArrayList<>();
    private Component errorMessage = null;
    private int errorDisplayTicks = 0;

    private ImageButton editMenuButton;
    private ImageButton toggleOpenButton;
    private ImageButton toggleEditButton;
    private ImageButton showAreaButton;
    private ImageButton clearCafeButton;
    private ImageButton financeButton;
    private EditBox nameField;
    private boolean isNameEditing = false;
    private ItemStack hoveredItemToRender = ItemStack.EMPTY;

    private enum FinanceTab {
        CURRENT,
        LAST,
        TOTAL
    }

    private enum HistoryRowType {
        DAY_HEADER,
        DISH,
        DAY_TOTAL
    }

    private record HistoryRow(HistoryRowType type, int sessionIndex, CafeSessionStats session, CafeSessionStats.DishSaleEntry dish) {
    }

    private boolean financePanelOpen = false;
    private FinanceTab activeFinanceTab = FinanceTab.CURRENT;
    private int financeScrollOffset = 0;
    private CafeSessionStats.DishSaleEntry hoveredDishEntry = null;
    private CafeSessionStats hoveredDaySession = null;
    private boolean hoveredDayIsBest = false;
    private final Set<Integer> expandedHistorySessions = new HashSet<>();

    public CafeManagerScreen(CafeManagerMenu pMenu, Inventory pPlayerInventory, Component pTitle) {
        super(pMenu, pPlayerInventory, pTitle);
        this.imageWidth = 176;
        this.imageHeight = 225;
    }

    public void setErrorMessage(Byte errorCode) {
        this.errorMessage = switch (errorCode) {
            case 0 -> Component.translatable("block.cozycafe.cafe_manager.no_sign");
            case 1 -> Component.translatable("block.cozycafe.cafe_manager.menu_too_small");
            case 2 -> Component.translatable("block.cozycafe.cafe_manager.menu_too_small_for_stars");
            case 3 -> Component.translatable("block.cozycafe.cafe_manager.already_opened");
            case 4 -> Component.translatable("block.cozycafe.cafe_manager.nearby_manager");
            default -> throw new IllegalStateException("Unexpected value: " + errorCode);
        };
        this.errorDisplayTicks = 240;
    }

    @Override
    protected void init() {
        super.init();
        int leftPos = this.getGuiLeft();
        int topPos = this.getGuiTop();
        cafeMenu = this.menu.getCafeMenu();
        this.editMenuButton = new ImageButton(leftPos + 20, topPos + 36, 17, 15, 224, 80, 16, GUI_LOCATION, 256, 256, (button) -> {
            if (!CafeManagerScreen.this.menu.getIsCafeOpen() && this.minecraft != null) {
                EvilPacketsIHateThem.sendToServer(new ServerBoundOpenMenuSelectorMenuPacket(this.menu.blockEntity.getBlockPos()));
            }
        }) {
            @Override
            public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
                super.renderWidget(guiGraphics, mouseX, mouseY, partialTick);
                this.setTooltip(Tooltip.create(Component.translatable(CafeManagerScreen.this.menu.getIsCafeOpen() ? "tooltip.cozycafe.cafe_manager.cannot_edit" : "gui.cozycafe.cafe_manager.edit_menu")));
            }
        };
        this.addRenderableWidget(this.editMenuButton);

        this.toggleOpenButton = new ImageButton(leftPos + 56, topPos + 192, 64, 24, 176, 0, 32, GUI_LOCATION, 256, 256, (button) -> {
            EvilPacketsIHateThem.sendToServer(new ServerBoundToggleCafeOpenPacket(this.menu.blockEntity.getBlockPos()));
        }) {
            @Override
            public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
                boolean open = CafeManagerScreen.this.menu.getIsCafeOpen();
                int yOffset = open ? 192 : 0;
                if (this.isHoveredOrFocused()) yOffset += 32;
                this.setTooltip(Tooltip.create(Component.translatable("gui.cozycafe.cafe_manager." + (open ? "close" : "open"))));
                guiGraphics.blit(GUI_LOCATION, this.getX(), this.getY(), 176, yOffset, this.width, this.height, 256, 256);
            }
        };
        this.addRenderableWidget(this.toggleOpenButton);

        this.nameField = new EditBox(this.font, leftPos + 40, topPos + 18, 96, 16, Component.empty());
        this.nameField.setMaxLength(32);
        this.nameField.setEditable(false);
        this.nameField.setVisible(false);
        this.addRenderableWidget(this.nameField);

        this.financeButton = new ImageButton(leftPos + 126, topPos + 35, 16, 16, 0, 0, 16, FINANCE_ICON_LOCATION, 16, 32, (button) -> {
            this.openFinancePanel();
        });
        this.addRenderableWidget(this.financeButton);

        this.toggleEditButton = new ImageButton(leftPos + 146, topPos + 36, 15, 15, 176, 80, 16, GUI_LOCATION, 256, 256, (button) -> {
            this.isNameEditing = !this.isNameEditing;
            this.nameField.setEditable(this.isNameEditing);
            this.nameField.setVisible(this.isNameEditing);

            if (!this.isNameEditing) {
                EvilPacketsIHateThem.sendToServer(new ServerBoundRenameCafePacket(this.menu.blockEntity.getBlockPos(), this.nameField.getValue()));
            } else {
                this.nameField.setValue(this.menu.getCafeName());
                this.nameField.setFocused(true);
            }
        });
        this.toggleEditButton.setTooltip(Tooltip.create(Component.translatable("gui.cozycafe.cafe_manager.edit_name")));
        this.addRenderableWidget(this.toggleEditButton);

        this.showAreaButton = new ImageButton(leftPos + this.imageWidth - 25, topPos + this.imageHeight - 29, 15, 15, 192, 80, 16, GUI_LOCATION, 256, 256, (button) -> {
            EvilPacketsIHateThem.sendToServer(new ServerBoundShowCafeAreaPacket(this.menu.blockEntity.getBlockPos()));
            this.onClose();
        });
        this.showAreaButton.setTooltip(Tooltip.create(Component.translatable("gui.cozycafe.cafe_manager.show_area")));
        this.addRenderableWidget(this.showAreaButton);

        this.clearCafeButton = new ImageButton(leftPos + 13, topPos + this.imageHeight - 29, 15, 15, 208, 80, 16, GUI_LOCATION, 256, 256, (button) -> {
            if (Screen.hasShiftDown()) {
                EvilPacketsIHateThem.sendToServer(new ServerBoundClearCafePacket(this.menu.blockEntity.getBlockPos()));
                this.onClose();
            }
        });
        this.clearCafeButton.setTooltip(Tooltip.create(Component.translatable("gui.cozycafe.cafe_manager.clear_data")));
        this.addRenderableWidget(this.clearCafeButton);

        this.updateMainWidgetsVisibility();
    }

    private void openFinancePanel() {
        this.financePanelOpen = true;
        this.activeFinanceTab = FinanceTab.CURRENT;
        this.financeScrollOffset = 0;
        this.expandedHistorySessions.clear();
        if (this.isNameEditing) {
            this.isNameEditing = false;
            this.nameField.setEditable(false);
            this.nameField.setVisible(false);
            this.nameField.setFocused(false);
        }
        this.updateMainWidgetsVisibility();
    }

    private void closeFinancePanel() {
        this.financePanelOpen = false;
        this.hoveredDishEntry = null;
        this.hoveredDaySession = null;
        this.hoveredDayIsBest = false;
        if (this.financeButton != null) {
            this.financeButton.setFocused(false);
        }
        this.setFocused(null);
        this.updateMainWidgetsVisibility();
    }

    private void updateMainWidgetsVisibility() {
        boolean showMain = !this.financePanelOpen;
        if (this.editMenuButton != null) this.editMenuButton.visible = showMain;
        if (this.toggleOpenButton != null) this.toggleOpenButton.visible = showMain;
        if (this.toggleEditButton != null) this.toggleEditButton.visible = showMain;
        if (this.showAreaButton != null) this.showAreaButton.visible = showMain;
        if (this.clearCafeButton != null) this.clearCafeButton.visible = showMain;
        if (this.financeButton != null) this.financeButton.visible = showMain;
        if (this.nameField != null && !showMain) {
            this.nameField.setVisible(false);
            this.nameField.setEditable(false);
        }
    }

    private CafeSessionStats getDisplayedCurrentSessionStats() {
        return this.menu.getIsCafeOpen() ? this.menu.getCurrentSessionStats() : EMPTY_SESSION;
    }

    private CafeSessionStats getSelectedSessionStats() {
        return this.activeFinanceTab == FinanceTab.LAST ? this.menu.getLastSessionStats() : this.getDisplayedCurrentSessionStats();
    }

    private List<HistoryRow> buildHistoryRows() {
        List<HistoryRow> rows = new ArrayList<>();
        List<CafeSessionStats> sessions = new ArrayList<>();
        CafeSessionStats current = this.menu.getCurrentSessionStats();
        if (this.menu.getIsCafeOpen() && !current.isEmpty()) {
            sessions.add(current);
        }
        sessions.addAll(this.menu.getSessionHistory());

        CafeSessionStats best = this.menu.getBestSessionStats();
        if (!best.isEmpty()) {
            boolean alreadyListed = false;
            for (CafeSessionStats s : sessions) {
                if (s.getMinecraftDay() == best.getMinecraftDay()
                        && s.getTotalRevenue() == best.getTotalRevenue()
                        && s.getTotalDishesSold() == best.getTotalDishesSold()) {
                    alreadyListed = true;
                    break;
                }
            }
            if (!alreadyListed) {
                sessions.add(0, best);
            }
        }

        for (int idx = 0; idx < sessions.size(); idx++) {
            CafeSessionStats session = sessions.get(idx);
            rows.add(new HistoryRow(HistoryRowType.DAY_HEADER, idx, session, null));
            if (this.expandedHistorySessions.contains(idx)) {
                for (CafeSessionStats.DishSaleEntry dish : session.getDishSalesList()) {
                    rows.add(new HistoryRow(HistoryRowType.DISH, idx, session, dish));
                }
                rows.add(new HistoryRow(HistoryRowType.DAY_TOTAL, idx, session, null));
            }
        }
        return rows;
    }

    private String formatCurrency(long amount) {
        return formatPrice(String.valueOf(Math.max(0L, amount)), false);
    }

    @Override
    public boolean keyPressed(int pKeyCode, int pScanCode, int pModifiers) {
        if (this.financePanelOpen) {
            if (pKeyCode == 256) {
                this.closeFinancePanel();
                return true;
            }
            return super.keyPressed(pKeyCode, pScanCode, pModifiers);
        }
        if (this.nameField.isFocused()) {
            if (pKeyCode == 256 || pKeyCode == 257) {
                this.isNameEditing = false;
                this.nameField.setEditable(false);
                this.nameField.setVisible(false);
                this.nameField.setFocused(false);
                this.menu.setName(this.nameField.getValue());
                return true;
            }

            this.nameField.keyPressed(pKeyCode, pScanCode, pModifiers);
            return true;
        }

        return super.keyPressed(pKeyCode, pScanCode, pModifiers);
    }

    @Override
    public boolean mouseClicked(double pMouseX, double pMouseY, int pButton) {
        if (this.financePanelOpen && pButton == 0) {
            int left = this.getGuiLeft();
            int top = this.getGuiTop();

            // Close / Back button (top-right of inner panel)
            if (pMouseX >= left + 148 && pMouseX < left + 162 && pMouseY >= top + 17 && pMouseY < top + 31) {
                this.closeFinancePanel();
                return true;
            }

            // Tab: Current
            if (pMouseX >= left + 14 && pMouseX < left + 62 && pMouseY >= top + 35 && pMouseY < top + 51) {
                this.activeFinanceTab = FinanceTab.CURRENT;
                this.financeScrollOffset = 0;
                return true;
            }

            // Tab: Last
            if (pMouseX >= left + 64 && pMouseX < left + 112 && pMouseY >= top + 35 && pMouseY < top + 51) {
                this.activeFinanceTab = FinanceTab.LAST;
                this.financeScrollOffset = 0;
                return true;
            }

            // Tab: Total (History)
            if (pMouseX >= left + 114 && pMouseX < left + 162 && pMouseY >= top + 35 && pMouseY < top + 51) {
                this.activeFinanceTab = FinanceTab.TOTAL;
                this.financeScrollOffset = 0;
                return true;
            }

            // Click on day header in Total tab to collapse/expand
            if (this.activeFinanceTab == FinanceTab.TOTAL) {
                int listX = left + 14;
                int listInnerY = top + 55;
                int listWidth = 148;
                int listInnerHeight = FINANCE_VISIBLE_ROWS * FINANCE_ROW_HEIGHT;
                if (pMouseX >= listX + 1 && pMouseX < listX + listWidth - 1 && pMouseY >= listInnerY && pMouseY < listInnerY + listInnerHeight) {
                    int clickedRowOffset = (int) ((pMouseY - listInnerY) / FINANCE_ROW_HEIGHT);
                    List<HistoryRow> rows = this.buildHistoryRows();
                    int rowIndex = this.financeScrollOffset + clickedRowOffset;
                    if (rowIndex >= 0 && rowIndex < rows.size()) {
                        HistoryRow row = rows.get(rowIndex);
                        if (row.type() == HistoryRowType.DAY_HEADER) {
                            if (!this.expandedHistorySessions.remove(row.sessionIndex())) {
                                this.expandedHistorySessions.add(row.sessionIndex());
                            }
                            return true;
                        }
                    }
                }
            }

            return true;
        }
        return super.mouseClicked(pMouseX, pMouseY, pButton);
    }

    @Override
    public boolean mouseScrolled(double pMouseX, double pMouseY, double pDelta) {
        if (this.financePanelOpen) {
            int totalRows = this.activeFinanceTab == FinanceTab.TOTAL
                    ? this.buildHistoryRows().size()
                    : this.getSelectedSessionStats().getDishSalesList().size();
            int maxScroll = Math.max(0, totalRows - FINANCE_VISIBLE_ROWS);
            if (maxScroll > 0) {
                this.financeScrollOffset = Mth.clamp((int) (this.financeScrollOffset - pDelta), 0, maxScroll);
            }
            return true;
        }
        return super.mouseScrolled(pMouseX, pMouseY, pDelta);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.errorDisplayTicks > 0) {
            this.errorDisplayTicks--;
            if (this.errorDisplayTicks == 0) {
                this.errorMessage = null;
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY) {
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float pPartialTick, int pMouseX, int pMouseY) {
        int left = this.getGuiLeft();
        int top = this.getGuiTop();
        gfx.blit(GUI_LOCATION, left, top, 0, 0.0F, 0.0F, this.imageWidth, this.imageHeight, TEXTURE_WIDTH, TEXTURE_HEIGHT);

        if (this.financePanelOpen) {
            this.renderFinancePanel(gfx, left, top, pMouseX, pMouseY);
            return;
        }

        if (!this.isNameEditing) {
            Component titleText = Component.literal(this.menu.getCafeName());
            PoseStack poseStack = gfx.pose();
            poseStack.pushPose();
            poseStack.translate(left + (this.imageWidth / 2.0f), top + 22, 0);
            gfx.drawString(this.font, titleText, -(this.font.width(titleText) / 2), 0, 0x181425, false);
            poseStack.popPose();
        }
        // Stars
        for (int i = 0; i < this.menu.getStars(); i++) {
            gfx.blit(GUI_LOCATION, this.leftPos + 57 + (i * 12), this.topPos + 34, 176, 112, 16, 16);
        }
        // Menu Items
        if (this.cafeMenu != null && !this.cafeMenu.isEmpty()) {
            int slotWidth = 29;
            int slotHeight = 25;
            int startX = this.leftPos + 20;
            int startY = this.topPos + 55;

            int maxColumns = 5;
            int hoveredIndex = -1;
            ItemStack hoveredItem = ItemStack.EMPTY;
            int index = 0;
            for (ItemStack menuItem : this.cafeMenu) {
                int col = index % maxColumns;
                int row = index / maxColumns;
                int itemX = startX + (col * slotWidth);
                int itemY = startY + (row * slotHeight) + (row * 2);

                CafeMenuItem cafeMenuItem = CafeMenuItemRegistry.INSTANCE.getForItem(menuItem.getItem());
                int backgroundOffset = switch (cafeMenuItem.category()) {
                    case MAIN -> 0;
                    case DRINK -> 16;
                    case DESSERT -> 32;
                };
                gfx.blit(GUI_LOCATION, itemX + 3, itemY + 7, 176 + backgroundOffset, 128, 16, 16);
                gfx.renderFakeItem(menuItem, itemX + 2, itemY + 4);

                gfx.renderItemDecorations(this.font, menuItem, itemX, itemY);
                if (pMouseX >= itemX && pMouseX < itemX + 20 + 2 && pMouseY >= itemY && pMouseY < itemY + 23 + 2) {
                    hoveredIndex = index;
                    hoveredItem = menuItem;
                }
                index++;
                if (row > 3) break;
            }
            if (hoveredIndex != -1 && !hoveredItem.isEmpty()) {
                this.hoveredItemToRender = hoveredItem;
            }
        }
    }

    private void renderFinancePanel(GuiGraphics gfx, int left, int top, int mouseX, int mouseY) {
        // Warm parchment inner panel matching Cozy Cafe clipboard palette
        gfx.fill(left + 11, top + 14, left + 165, top + 215, 0xFFD9C3AC);

        // Header bar
        gfx.fill(left + 14, top + 16, left + 146, top + 32, 0xFFC5A589);
        gfx.fill(left + 14, top + 31, left + 146, top + 32, 0xFF9C7A5C);
        Component title = Component.translatable("gui.cozycafe.finance.title");
        gfx.drawString(this.font, title, left + 19, top + 20, 0x181425, false);

        // Back/Close button (top-right)
        boolean closeHovered = mouseX >= left + 148 && mouseX < left + 162 && mouseY >= top + 17 && mouseY < top + 31;
        gfx.fill(left + 148, top + 17, left + 162, top + 31, closeHovered ? 0xFFA64444 : 0xFF8C3333);
        gfx.drawString(this.font, Component.literal("X"), left + 152, top + 20, 0xFFFFFF, false);

        // Tabs: Current | Last | Total
        boolean currentTabHovered = mouseX >= left + 14 && mouseX < left + 62 && mouseY >= top + 35 && mouseY < top + 51;
        boolean lastTabHovered = mouseX >= left + 64 && mouseX < left + 112 && mouseY >= top + 35 && mouseY < top + 51;
        boolean totalTabHovered = mouseX >= left + 114 && mouseX < left + 162 && mouseY >= top + 35 && mouseY < top + 51;

        int currentBg = this.activeFinanceTab == FinanceTab.CURRENT ? 0xFFE9D8C5 : (currentTabHovered ? 0xFFD0B499 : 0xFFC5A589);
        int lastBg = this.activeFinanceTab == FinanceTab.LAST ? 0xFFE9D8C5 : (lastTabHovered ? 0xFFD0B499 : 0xFFC5A589);
        int totalBg = this.activeFinanceTab == FinanceTab.TOTAL ? 0xFFE9D8C5 : (totalTabHovered ? 0xFFD0B499 : 0xFFC5A589);

        drawTabBox(gfx, left + 14, top + 35, 48, 16, currentBg, this.activeFinanceTab == FinanceTab.CURRENT);
        drawTabBox(gfx, left + 64, top + 35, 48, 16, lastBg, this.activeFinanceTab == FinanceTab.LAST);
        drawTabBox(gfx, left + 114, top + 35, 48, 16, totalBg, this.activeFinanceTab == FinanceTab.TOTAL);

        Component currentTabLabel = Component.translatable("gui.cozycafe.finance.tab_current");
        Component lastTabLabel = Component.translatable("gui.cozycafe.finance.tab_last");
        Component totalTabLabel = Component.translatable("gui.cozycafe.finance.tab_total");
        gfx.drawString(this.font, trimToWidth(currentTabLabel.getString(), 44), left + 14 + (48 - Math.min(44, this.font.width(currentTabLabel))) / 2, top + 39, 0x181425, false);
        gfx.drawString(this.font, trimToWidth(lastTabLabel.getString(), 44), left + 64 + (48 - Math.min(44, this.font.width(lastTabLabel))) / 2, top + 39, 0x181425, false);
        gfx.drawString(this.font, trimToWidth(totalTabLabel.getString(), 44), left + 114 + (48 - Math.min(44, this.font.width(totalTabLabel))) / 2, top + 39, 0x181425, false);

        // List container (1px border top/bottom + 6 * 20px rows = 122px)
        int listX = left + 14;
        int listY = top + 54;
        int listWidth = 148;
        int listInnerHeight = FINANCE_VISIBLE_ROWS * FINANCE_ROW_HEIGHT;
        int listHeight = listInnerHeight + 2;
        gfx.fill(listX, listY, listX + listWidth, listY + listHeight, 0xFFE6D4C0);

        if (this.activeFinanceTab == FinanceTab.TOTAL) {
            this.renderFinanceHistoryList(gfx, listX, listY + 1, listWidth, listInnerHeight, mouseX, mouseY);
        } else {
            this.renderFinanceSessionList(gfx, listX, listY + 1, listWidth, listInnerHeight, mouseX, mouseY, this.getSelectedSessionStats());
        }
        gfx.renderOutline(listX, listY, listWidth, listHeight, 0xFF9C7A5C);

        // Footer summary box
        int footerY = top + 178;
        gfx.fill(left + 14, footerY, left + 162, top + 212, 0xFFC5A589);
        gfx.renderOutline(left + 14, footerY, 148, 34, 0xFF9C7A5C);

        int footerDishes;
        long footerRevenue;
        if (this.activeFinanceTab == FinanceTab.TOTAL) {
            footerDishes = this.menu.getAllTimeDishesSold();
            footerRevenue = this.menu.getAllTimeRevenue();
        } else {
            CafeSessionStats stats = this.getSelectedSessionStats();
            footerDishes = stats.getTotalDishesSold();
            footerRevenue = stats.getTotalRevenue();
        }

        Component totalDishesLabel = Component.translatable("gui.cozycafe.finance.total_dishes", footerDishes);
        Component totalRevLabel = Component.translatable("gui.cozycafe.finance.total_revenue", formatCurrency(footerRevenue));
        gfx.drawString(this.font, trimToWidth(totalDishesLabel.getString(), 138), left + 19, footerY + 6, 0x181425, false);
        gfx.drawString(this.font, trimToWidth(totalRevLabel.getString(), 138), left + 19, footerY + 19, 0x5A3921, false);
    }

    private void renderFinanceSessionList(GuiGraphics gfx, int listX, int listY, int listWidth, int listHeight, int mouseX, int mouseY, CafeSessionStats stats) {
        List<CafeSessionStats.DishSaleEntry> entries = stats.getDishSalesList();
        int maxScroll = Math.max(0, entries.size() - FINANCE_VISIBLE_ROWS);
        this.financeScrollOffset = Mth.clamp(this.financeScrollOffset, 0, maxScroll);

        if (entries.isEmpty()) {
            Component emptyText = Component.translatable("gui.cozycafe.finance.no_sales");
            gfx.drawString(this.font, emptyText, listX + (listWidth - this.font.width(emptyText)) / 2, listY + (listHeight / 2) - 4, 0x6E5540, false);
            return;
        }

        int contentWidth = listWidth - 7;
        int visibleCount = Math.min(FINANCE_VISIBLE_ROWS, entries.size() - this.financeScrollOffset);

        for (int i = 0; i < visibleCount; i++) {
            CafeSessionStats.DishSaleEntry entry = entries.get(this.financeScrollOffset + i);
            int rowX = listX + 1;
            int rowY = listY + (i * FINANCE_ROW_HEIGHT);
            this.renderDishRow(gfx, entry, rowX, rowY, contentWidth, i, i < visibleCount - 1, mouseX, mouseY);
        }

        this.renderScrollbar(gfx, listX, listY, listWidth, listHeight, entries.size(), maxScroll);
    }

    private void renderFinanceHistoryList(GuiGraphics gfx, int listX, int listY, int listWidth, int listHeight, int mouseX, int mouseY) {
        List<HistoryRow> rows = this.buildHistoryRows();
        int maxScroll = Math.max(0, rows.size() - FINANCE_VISIBLE_ROWS);
        this.financeScrollOffset = Mth.clamp(this.financeScrollOffset, 0, maxScroll);

        if (rows.isEmpty()) {
            Component emptyText = Component.translatable("gui.cozycafe.finance.no_sales");
            gfx.drawString(this.font, emptyText, listX + (listWidth - this.font.width(emptyText)) / 2, listY + (listHeight / 2) - 4, 0x6E5540, false);
            return;
        }

        int contentWidth = listWidth - 7;
        int visibleCount = Math.min(FINANCE_VISIBLE_ROWS, rows.size() - this.financeScrollOffset);

        long bestDayRevenue = 0L;
        for (HistoryRow r : rows) {
            if (r.type() == HistoryRowType.DAY_HEADER && r.session().getTotalRevenue() > bestDayRevenue) {
                bestDayRevenue = r.session().getTotalRevenue();
            }
        }

        for (int i = 0; i < visibleCount; i++) {
            HistoryRow row = rows.get(this.financeScrollOffset + i);
            int rowX = listX + 1;
            int rowY = listY + (i * FINANCE_ROW_HEIGHT);
            boolean drawDivider = i < visibleCount - 1;

            if (row.type() == HistoryRowType.DAY_HEADER) {
                boolean collapsed = !this.expandedHistorySessions.contains(row.sessionIndex());
                boolean hovered = mouseX >= rowX && mouseX < rowX + contentWidth && mouseY >= rowY && mouseY < rowY + FINANCE_ROW_HEIGHT;
                boolean isBestDay = bestDayRevenue > 0L && row.session().getTotalRevenue() == bestDayRevenue;
                int bgColor = isBestDay
                        ? (hovered ? 0xFFDDBB78 : 0xFFE6C88C)
                        : (hovered ? 0xFFC5A589 : 0xFFD2B79E);
                gfx.fill(rowX, rowY, rowX + contentWidth, rowY + FINANCE_ROW_HEIGHT, bgColor);

                if (hovered) {
                    this.hoveredDaySession = row.session();
                    this.hoveredDayIsBest = isBestDay;
                }

                String prefix = collapsed ? "+ " : "- ";
                String dayStr = Component.translatable("gui.cozycafe.finance.date.day", Math.max(1, row.session().getMinecraftDay())).getString();
                String rightStr = collapsed ? ("$" + formatCurrency(row.session().getTotalRevenue())) : ("x" + row.session().getTotalDishesSold());
                int rightWidth = this.font.width(rightStr);
                int rightLimitX = rowX + contentWidth - rightWidth - 6;

                int cursorX = rowX + 4;
                gfx.drawString(this.font, prefix, cursorX, rowY + 6, 0x181425, false);
                cursorX += this.font.width(prefix);

                String seasonKey = row.session().getSeasonKey();
                if (this.renderSeasonIcon(gfx, seasonKey, cursorX, rowY + 5)) {
                    cursorX += 11;
                }

                int starReserve = isBestDay ? (this.font.width("★") + 3) : 0;
                int maxDayWidth = Math.max(16, rightLimitX - cursorX - starReserve);
                String trimmedDay = trimToWidth(dayStr, maxDayWidth);
                gfx.drawString(this.font, trimmedDay, cursorX, rowY + 6, 0x181425, false);
                cursorX += this.font.width(trimmedDay);

                if (isBestDay && cursorX + 3 + this.font.width("★") <= rightLimitX) {
                    gfx.drawString(this.font, "★", cursorX + 3, rowY + 6, 0xB87300, false);
                }

                gfx.drawString(this.font, rightStr, rowX + contentWidth - rightWidth - 3, rowY + 6, collapsed ? 0x7A4B00 : 0x5A3921, false);

                if (drawDivider) {
                    gfx.fill(rowX, rowY + FINANCE_ROW_HEIGHT - 1, rowX + contentWidth, rowY + FINANCE_ROW_HEIGHT, 0xFF9C7A5C);
                }
            } else if (row.type() == HistoryRowType.DISH) {
                this.renderDishRow(gfx, row.dish(), rowX, rowY, contentWidth, i, drawDivider, mouseX, mouseY);
            } else if (row.type() == HistoryRowType.DAY_TOTAL) {
                gfx.fill(rowX, rowY, rowX + contentWidth, rowY + FINANCE_ROW_HEIGHT, 0xFFDEC8B0);
                Component dayTotalLabel = Component.translatable("gui.cozycafe.finance.day_total", formatCurrency(row.session().getTotalRevenue()));
                String totalStr = dayTotalLabel.getString();
                int totalWidth = this.font.width(totalStr);
                gfx.drawString(this.font, trimToWidth(totalStr, contentWidth - 8), Math.max(rowX + 4, rowX + contentWidth - totalWidth - 3), rowY + 6, 0x7A4B00, false);

                if (drawDivider) {
                    gfx.fill(rowX, rowY + FINANCE_ROW_HEIGHT - 1, rowX + contentWidth, rowY + FINANCE_ROW_HEIGHT, 0xFF9C7A5C);
                }
            }
        }

        this.renderScrollbar(gfx, listX, listY, listWidth, listHeight, rows.size(), maxScroll);
    }

    private void renderDishRow(GuiGraphics gfx, CafeSessionStats.DishSaleEntry entry, int rowX, int rowY, int contentWidth, int index, boolean drawDivider, int mouseX, int mouseY) {
        boolean rowHovered = mouseX >= rowX && mouseX < rowX + contentWidth && mouseY >= rowY && mouseY < rowY + FINANCE_ROW_HEIGHT;
        if (rowHovered) {
            gfx.fill(rowX, rowY, rowX + contentWidth, rowY + FINANCE_ROW_HEIGHT, 0xFFD9C0A7);
            this.hoveredDishEntry = entry;
        } else if (index % 2 == 1) {
            gfx.fill(rowX, rowY, rowX + contentWidth, rowY + FINANCE_ROW_HEIGHT, 0xFFDFCBB5);
        }

        ItemStack stack = entry.createDisplayStack();
        if (!stack.isEmpty()) {
            gfx.renderFakeItem(stack, rowX + 2, rowY + 2);
            gfx.renderItemDecorations(this.font, stack, rowX + 2, rowY + 2);
        }

        String revStr = "$" + formatCurrency(entry.getTotalRevenue());
        String qtyStr = "x" + entry.getQuantitySold();
        int revWidth = this.font.width(revStr);
        int qtyWidth = this.font.width(qtyStr);

        int revX = rowX + contentWidth - revWidth - 3;
        int qtyX = revX - qtyWidth - 5;

        String rawName = stack.isEmpty() ? entry.getItemId().getPath() : stack.getHoverName().getString();
        int maxNameWidth = Math.max(16, qtyX - (rowX + 21) - 3);
        String displayName = trimToWidth(rawName, maxNameWidth);

        gfx.drawString(this.font, displayName, rowX + 21, rowY + 6, 0x181425, false);
        gfx.drawString(this.font, qtyStr, qtyX, rowY + 6, 0x5A3921, false);
        gfx.drawString(this.font, revStr, revX, rowY + 6, 0x7A4B00, false);

        if (drawDivider) {
            gfx.fill(rowX + 2, rowY + FINANCE_ROW_HEIGHT - 1, rowX + contentWidth - 2, rowY + FINANCE_ROW_HEIGHT, 0xFFCBB197);
        }
    }

    private void renderScrollbar(GuiGraphics gfx, int listX, int listY, int listWidth, int listHeight, int totalItems, int maxScroll) {
        int barX = listX + listWidth - 5;
        int barY = listY + 1;
        int barHeight = listHeight - 2;
        gfx.fill(barX, barY, barX + 3, barY + barHeight, maxScroll > 0 ? 0xFFC5A589 : 0xFFD8C5B0);
        if (maxScroll > 0) {
            int thumbHeight = Math.max(14, (int) ((float) FINANCE_VISIBLE_ROWS / totalItems * barHeight));
            int thumbY = barY + (int) ((float) this.financeScrollOffset / maxScroll * (barHeight - thumbHeight));
            gfx.fill(barX, thumbY, barX + 3, thumbY + thumbHeight, 0xFF7A5638);
        }
    }

    private boolean renderSeasonIcon(GuiGraphics gfx, String seasonKey, int x, int y) {
        if (seasonKey == null || seasonKey.isEmpty()) {
            return false;
        }
        int fallbackU = switch (seasonKey) {
            case "spring" -> 0;
            case "summer" -> 9;
            case "autumn" -> 18;
            case "winter" -> 27;
            default -> -1;
        };
        if (fallbackU < 0) {
            return false;
        }
        ResourceLocation hudIcon = SEASON_ICON_CACHE.computeIfAbsent(seasonKey, key -> {
            ResourceLocation candidate = ResourceLocation.fromNamespaceAndPath("seasonhud", "textures/season/" + key + ".png");
            return Minecraft.getInstance().getResourceManager().getResource(candidate).isPresent() ? candidate : SEASON_ICONS_LOCATION;
        });
        if (hudIcon.equals(SEASON_ICONS_LOCATION)) {
            gfx.blit(SEASON_ICONS_LOCATION, x, y, fallbackU, 0, 9, 9, 36, 9);
        } else {
            gfx.blit(hudIcon, x, y, 0, 0, 9, 9, 9, 9);
        }
        return true;
    }

    private Component getQualityComponent(String qualityKey) {
        String qfKey = "quality_type.quality_food." + qualityKey;
        String resolvedKey = Language.getInstance().has(qfKey) ? qfKey : ("gui.cozycafe.quality." + qualityKey);
        Component text = Component.translatable(resolvedKey);
        ChatFormatting color = switch (qualityKey) {
            case "iron" -> ChatFormatting.WHITE;
            case "gold" -> ChatFormatting.GOLD;
            case "diamond" -> text.getString().equalsIgnoreCase("Diamond") ? ChatFormatting.AQUA : ChatFormatting.LIGHT_PURPLE;
            default -> ChatFormatting.GRAY;
        };
        return text.copy().withStyle(color);
    }

    private void drawTabBox(GuiGraphics gfx, int x, int y, int width, int height, int bgColor, boolean active) {
        gfx.fill(x, y, x + width, y + height, bgColor);
        gfx.renderOutline(x, y, width, height, active ? 0xFF5A3921 : 0xFF9C7A5C);
    }

    private String trimToWidth(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisWidth = this.font.width(ellipsis);
        String trimmed = this.font.plainSubstrByWidth(text, Math.max(0, maxWidth - ellipsisWidth));
        return trimmed + ellipsis;
    }

    @Override
    public void render(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
        this.hoveredItemToRender = ItemStack.EMPTY;
        this.hoveredDishEntry = null;
        this.hoveredDaySession = null;
        this.hoveredDayIsBest = false;
        this.renderBackground(pGuiGraphics);
        super.render(pGuiGraphics, pMouseX, pMouseY, pPartialTick);

        if (this.financePanelOpen) {
            if (this.hoveredDishEntry != null) {
                ItemStack stack = this.hoveredDishEntry.createDisplayStack();
                List<Component> tooltip = new ArrayList<>();
                tooltip.add((stack.isEmpty() ? Component.literal(this.hoveredDishEntry.getItemId().toString()) : stack.getHoverName().copy()).withStyle(ChatFormatting.GOLD));
                if (!this.hoveredDishEntry.getQualityKey().isEmpty()) {
                    Component qualityName = getQualityComponent(this.hoveredDishEntry.getQualityKey());
                    tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.quality", qualityName).withStyle(ChatFormatting.GRAY));
                }
                tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.sold", this.hoveredDishEntry.getQuantitySold()).withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.unit_price", formatCurrency(this.hoveredDishEntry.getAverageUnitPrice())).withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.dish_revenue", formatCurrency(this.hoveredDishEntry.getTotalRevenue())).withStyle(ChatFormatting.YELLOW));
                pGuiGraphics.renderComponentTooltip(this.font, tooltip, pMouseX, pMouseY);
            } else if (this.hoveredDaySession != null) {
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(SeasonDateUtils.formatSessionDate(this.hoveredDaySession.getMinecraftDay(), this.hoveredDaySession.getSeasonKey()).copy().withStyle(ChatFormatting.GOLD));
                if (this.hoveredDayIsBest) {
                    tooltip.add(Component.literal("★ ").append(Component.translatable("gui.cozycafe.finance.tooltip.best_day")).withStyle(ChatFormatting.YELLOW));
                }
                tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.dishes", this.hoveredDaySession.getTotalDishesSold()).withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.revenue", formatCurrency(this.hoveredDaySession.getTotalRevenue())).withStyle(ChatFormatting.YELLOW));
                pGuiGraphics.renderComponentTooltip(this.font, tooltip, pMouseX, pMouseY);
            }
            return;
        }

        this.renderTooltip(pGuiGraphics, pMouseX, pMouseY);

        if (this.financeButton != null && this.financeButton.visible && this.financeButton.isHovered()) {
            CafeSessionStats current = this.getDisplayedCurrentSessionStats();
            CafeSessionStats last = this.menu.getLastSessionStats();
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.current_header").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.revenue", formatCurrency(current.getTotalRevenue())).withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.dishes", current.getTotalDishesSold()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.empty());
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.last_header").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.revenue", formatCurrency(last.getTotalRevenue())).withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.dishes", last.getTotalDishesSold()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.empty());
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.all_time_header").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.revenue", formatCurrency(this.menu.getAllTimeRevenue())).withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.dishes", this.menu.getAllTimeDishesSold()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.empty());
            tooltip.add(Component.translatable("gui.cozycafe.finance.tooltip.click_hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            pGuiGraphics.renderComponentTooltip(this.font, tooltip, pMouseX, pMouseY);
        }

        if (this.errorMessage != null) {
            pGuiGraphics.renderComponentTooltip(this.font, wrapErrorText(this.font, this.errorMessage), this.leftPos + 11, this.topPos + 156);
        }
        if (!this.hoveredItemToRender.isEmpty()) {
            CafeMenuItem cafeMenuItem = CafeMenuItemRegistry.INSTANCE.getForItem(this.hoveredItemToRender.getItem());
            if (cafeMenuItem != null) {
                List<Component> tooltipList = new ArrayList<>(getTooltipFromItem(Minecraft.getInstance(), this.hoveredItemToRender));
                tooltipList.add(Component.translatable("gui.cozycafe.menu_selector.price", formatPrice(cafeMenuItem.price())));
                tooltipList.add(Component.translatable("gui.cozycafe.menu_selector.item_category", Component.translatable("category.cozycafe." + cafeMenuItem.category().toString().toLowerCase()).getString()).withStyle(ChatFormatting.GRAY));

                if (cafeMenuItem.bowlFood()) {
                    tooltipList.add(Component.translatable("gui.cozycafe.menu_selector.bowl_food").withStyle(ChatFormatting.GRAY));
                }
                if (cafeMenuItem.bottleDrink()) {
                    tooltipList.add(Component.translatable("gui.cozycafe.menu_selector.bottle_drink").withStyle(ChatFormatting.RED));
                }
                pGuiGraphics.renderTooltip(this.font, tooltipList, this.hoveredItemToRender.getTooltipImage(), pMouseX, pMouseY);
            }
        }
    }

    private List<Component> wrapErrorText(Font font, Component component) {
        List<Component> errorComps = new ArrayList<>();
        List<FormattedText> lines = font.getSplitter().splitLines(component, 148, Style.EMPTY);

        errorComps.add(Component.translatable("tooltip.cozycafe.cafe_manager.error").withStyle(ChatFormatting.RED));
        for (FormattedText line : lines) {
            if (line instanceof Component comp) {
                errorComps.add(comp);
            } else {
                errorComps.add(Component.literal(line.getString()));
            }
        }

        return errorComps;
    }
}
