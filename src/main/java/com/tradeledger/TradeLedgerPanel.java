
package com.tradeledger;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.FlowLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.ui.PluginPanel;

public class TradeLedgerPanel extends PluginPanel
{
    private static final Color BACKGROUND = new Color(39, 39, 39);
    private static final Color SECONDARY = new Color(190, 190, 190);
    private static final Color PROFIT_COLOR = new Color(115, 177, 52);
    private static final Color LOSS_COLOR = new Color(205, 91, 67);
    private static final Color HISTORY_SOLD = new Color(0xC86D03);
    private static final Color HISTORY_BOUGHT = new Color(0xB2C803);

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    private final ItemManager itemManager;
    private final List<TradeTransaction> transactions = new ArrayList<>();
    private final List<RecordedSale> recordedSales = new ArrayList<>();
    private final TradeLedgerStorage storage;
    private final TradeLedgerConfig config;

    private final List<TradeTransaction> previewTransactions = new ArrayList<>();
    private final List<RecordedSale> previewSales = new ArrayList<>();
    private final List<Component> mainComponents = new ArrayList<>();
    private boolean showingDetails;
    private final JPanel overviewPanel = new JPanel();
    private final JPanel cardsPanel = new JPanel();

    private final JComboBox<String> filterBox = new JComboBox<>(
            new String[]
                    {
                            "All trades",
                            "Open",
                            "Completed",
                            "Canceled"
                    }
    );

    public TradeLedgerPanel(ItemManager itemManager, TradeLedgerStorage storage, TradeLedgerConfig config)
    {
        super();

        this.itemManager = itemManager;
        this.storage = storage;
        this.config = config;
        TradeLedgerStorage.LoadedData saved = storage.load();
        transactions.addAll(saved.purchases);
        recordedSales.addAll(saved.sales);

        createPreviewData();
        setBackground(BACKGROUND);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(10, 7, 10, 7));

        buildInterface();
        refresh();
        mainComponents.addAll(java.util.Arrays.asList(getComponents()));
    }

    @Override
    public void onActivate()
    {
        refresh();
    }

    @Override
    public void onDeactivate()
    {
    }

    private void buildInterface()
    {
        JLabel title = new JLabel("Trade Ledger");
        title.setForeground(Color.WHITE);
        title.setAlignmentX(LEFT_ALIGNMENT);
        TradeLedgerFonts.regular(title);

        add(title);
        add(Box.createVerticalStrut(7));

        JLabel subtitle = new JLabel("Grand Exchange trading overview");
        subtitle.setForeground(SECONDARY);
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        TradeLedgerFonts.regular(subtitle);

        add(subtitle);
        add(Box.createVerticalStrut(14));

        add(createSectionTitle("Overview"));
        add(Box.createVerticalStrut(10));

        overviewPanel.setOpaque(false);
        overviewPanel.setLayout(new GridLayout(0, 1, 0, 8));
        overviewPanel.setAlignmentX(LEFT_ALIGNMENT);
        overviewPanel.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 340)
        );

        add(overviewPanel);
        add(Box.createVerticalStrut(15));

        JPanel managementPanel = new JPanel();
        managementPanel.setOpaque(false);
        managementPanel.setLayout(
                new BoxLayout(managementPanel, BoxLayout.Y_AXIS)
        );
        managementPanel.setAlignmentX(LEFT_ALIGNMENT);

        JButton clearButton = new JButton("Clear history");
        TradeLedgerFonts.regular(clearButton);
        clearButton.setAlignmentX(LEFT_ALIGNMENT);
        clearButton.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 42)
        );
        clearButton.setToolTipText("Delete all transaction records");
        clearButton.addActionListener(event -> clearHistory());

        JButton recalculateButton = new JButton("Recalculate");
        TradeLedgerFonts.regular(recalculateButton);
        recalculateButton.setAlignmentX(LEFT_ALIGNMENT);
        recalculateButton.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 42)
        );
        recalculateButton.setToolTipText(
                "Rebuild the overview from the transaction records"
        );
        recalculateButton.addActionListener(event -> refresh());

        managementPanel.add(clearButton);
        managementPanel.add(Box.createVerticalStrut(6));
        managementPanel.add(recalculateButton);

        add(managementPanel);
        add(Box.createVerticalStrut(20));

        JLabel tradesTitle = createSectionTitle("Trades");
        add(tradesTitle);
        add(Box.createVerticalStrut(8));

        filterBox.setAlignmentX(LEFT_ALIGNMENT);
        filterBox.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 38)
        );
        TradeLedgerFonts.regular(filterBox);
        filterBox.addActionListener(event -> refreshCards());

        add(filterBox);
        add(Box.createVerticalStrut(12));

        cardsPanel.setOpaque(false);
        cardsPanel.setLayout(new BoxLayout(cardsPanel, BoxLayout.Y_AXIS));
        cardsPanel.setAlignmentX(LEFT_ALIGNMENT);

        add(cardsPanel);
    }

    private JLabel createSectionTitle(String title)
    {
        JLabel label = new JLabel(title);
        label.setForeground(Color.WHITE);
        label.setAlignmentX(LEFT_ALIGNMENT);
        TradeLedgerFonts.regular(label);
        return label;
    }

    private JPanel createOverviewRow(
            String label,
            String value,
            Color color)
    {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(new Color(48, 48, 48));
        panel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(80, 72, 58)),
                        BorderFactory.createEmptyBorder(10, 10, 10, 10)
                )
        );

        JLabel labelComponent = new JLabel(label);
        labelComponent.setForeground(SECONDARY);
        labelComponent.setAlignmentX(LEFT_ALIGNMENT);
        TradeLedgerFonts.regular(labelComponent);

        JLabel valueComponent = new JLabel(value);
        valueComponent.setForeground(color);
        valueComponent.setAlignmentX(LEFT_ALIGNMENT);
        TradeLedgerFonts.bold(valueComponent);

        panel.add(labelComponent);
        panel.add(Box.createVerticalStrut(5));
        panel.add(valueComponent);

        return panel;
    }

    public void refreshOverviewSettings()
    {
        if (showingDetails) restoreMainView();
        else refresh();
    }

    private List<TradeTransaction> currentTrades()
    {
        return config.previewData() ? previewTransactions : transactions;
    }

    private List<RecordedSale> currentSales()
    {
        return config.previewData() ? previewSales : recordedSales;
    }

    /**
     * Match a newly filled GE sale to the oldest open recorded purchases.
     * Gross proceeds are exact offer deltas. Tax is an estimate because
     * GrandExchangeOfferChanged does not expose the tax actually deducted.
     * Returns the number of sold items successfully matched to purchases.
     */
    public int recordSaleFill(int itemId, int quantity, long gross)
    {
        return recordSaleFill(itemId, quantity, gross, "");
    }

    public int recordSaleFill(int itemId, int quantity, long gross, String orderId)
    {
        if (itemId <= 0 || quantity <= 0 || gross <= 0)
        {
            return 0;
        }

        List<TradeTransaction> eligible = new ArrayList<>();
        for (TradeTransaction transaction : transactions)
        {
            if (transaction.getItemId() == itemId
                && transaction.getStatus() == TradeTransaction.Status.OPEN
                && transaction.getQuantityRemaining() > 0)
            {
                eligible.add(transaction);
            }
        }
        eligible.sort(Comparator.comparing(TradeTransaction::getBoughtAt));

        int available = 0;
        for (TradeTransaction transaction : eligible)
        {
            available += transaction.getQuantityRemaining();
        }
        int matched = Math.min(quantity, available);
        if (matched == 0)
        {
            return 0;
        }

        // Allocate only the proportion of proceeds belonging to tracked items.
        long trackedGross = gross * matched / quantity;
        long trackedTax = estimateTax(trackedGross, matched);
        int remaining = matched;
        long assignedGross = 0;
        long assignedTax = 0;
        LocalDateTime timestamp = LocalDateTime.now();

        for (TradeTransaction transaction : eligible)
        {
            if (remaining == 0)
            {
                break;
            }
            int take = Math.min(remaining, transaction.getQuantityRemaining());
            int alreadyAssignedQuantity = matched - remaining;
            int newAssignedQuantity = alreadyAssignedQuantity + take;
            long cumulativeGross = trackedGross * newAssignedQuantity / matched;
            long cumulativeTax = trackedTax * newAssignedQuantity / matched;
            long partGross = cumulativeGross - assignedGross;
            long partTax = cumulativeTax - assignedTax;

            transaction.recordSaleTotals(take, partGross, partTax, timestamp, orderId);
            assignedGross = cumulativeGross;
            assignedTax = cumulativeTax;
            remaining -= take;
        }

        persist();
        refresh();
        return matched;
    }

    private static long estimateTax(long gross, int quantity)
    {
        if (gross <= 0 || quantity <= 0)
        {
            return 0;
        }
        // GE tax is 2% of execution price, capped at 5m per item.
        // The offer API supplies only aggregate gross, so this is an estimate.
        long average = gross / quantity;
        long perItemTax = Math.min(5_000_000L, average / 50L);
        return Math.min(gross, perItemTax * quantity);
    }

    private void refresh()
    {
        refreshOverview();
        refreshCards();
    }

    private void refreshOverview()
    {
        long invested = 0;
        long realizedProfit = 0;
        long inventoryQuantity = 0;
        int openTrades = 0;
        int completedTrades = 0;

        for (TradeTransaction transaction : currentTrades())
        {
            if (!transaction.isIncludedInOverview())
            {
                continue;
            }

            invested += transaction.getRemainingCost();
            realizedProfit += transaction.getRealizedProfit();
            inventoryQuantity += transaction.getQuantityRemaining();

            if (transaction.getStatus() == TradeTransaction.Status.OPEN)
            {
                openTrades++;
            }
            else if (
                    transaction.getStatus() == TradeTransaction.Status.COMPLETED)
            {
                completedTrades++;
            }
        }

        overviewPanel.removeAll();

        if (config.showGpInvested())
        {
            overviewPanel.add(createOverviewRow("GP Invested", formatGp(invested), Color.WHITE));
        }
        if (config.showRealizedProfit())
        {
            overviewPanel.add(createOverviewRow("Realized profit", formatSignedGp(realizedProfit),
                realizedProfit >= 0 ? PROFIT_COLOR : LOSS_COLOR));
        }
        if (config.showItemsRemaining())
        {
            overviewPanel.add(createOverviewRow("Items remaining", formatNumber(inventoryQuantity), Color.WHITE));
        }
        if (config.showTradeCounts())
        {
            overviewPanel.add(createOverviewRow("Open / completed",
                openTrades + " / " + completedTrades, Color.WHITE));
        }

        overviewPanel.revalidate();
        overviewPanel.repaint();
    }

    private void refreshCards()
    {
        cardsPanel.removeAll();
        String selectedFilter = (String) filterBox.getSelectedItem();
        List<Object> visible = new ArrayList<>();

        for (TradeTransaction transaction : currentTrades())
        {
            if (matchesFilter(transaction, selectedFilter))
            {
                visible.add(transaction);
            }
        }
        if (selectedFilter == null || "All trades".equals(selectedFilter))
        {
            visible.addAll(currentSales());
        }

        if (config.cardMode() == TradeLedgerConfig.CardMode.AVERAGE)
        {
            Map<Integer, List<TradeTransaction>> groups = new LinkedHashMap<>();
            List<Object> grouped = new ArrayList<>();
            for (Object record : visible)
            {
                if (record instanceof TradeTransaction)
                {
                    TradeTransaction trade = (TradeTransaction) record;
                    groups.computeIfAbsent(trade.getItemId(), id -> new ArrayList<>()).add(trade);
                }
                else grouped.add(record);
            }
            for (List<TradeTransaction> group : groups.values())
            {
                grouped.add(group.size() == 1 ? group.get(0) : aggregate(group));
            }
            visible = grouped;
        }

        visible.sort((a, b) ->
        {
            LocalDateTime timeA = a instanceof TradeTransaction
                ? ((TradeTransaction) a).getLastActivityAt()
                : ((RecordedSale) a).getRecordedAt();
            LocalDateTime timeB = b instanceof TradeTransaction
                ? ((TradeTransaction) b).getLastActivityAt()
                : ((RecordedSale) b).getRecordedAt();
            return timeB.compareTo(timeA);
        });

        if (visible.isEmpty())
        {
            JLabel emptyLabel = new JLabel("No transactions to display.");
            emptyLabel.setForeground(SECONDARY);
            emptyLabel.setAlignmentX(LEFT_ALIGNMENT);
            TradeLedgerFonts.regular(emptyLabel);
            cardsPanel.add(emptyLabel);
        }
        else
        {
            for (Object record : visible)
            {
                if (record instanceof TradeTransaction)
                {
                    TradeTransaction transaction = (TradeTransaction) record;
                    TransactionCard card = new TransactionCard(
                        transaction,
                        itemManager,
                        () -> manageTrade(transaction, "cancel"),
                        () -> manageTrade(transaction, "restore"),
                        () -> manageTrade(transaction, "delete"),
                        () -> manageTrade(transaction, "note"),
                        () -> showItemHistory(transaction.getItemId()),
                        null
                    );
                    bindPurchaseIcon(card, transaction.getItemId());
                    cardsPanel.add(card);
                }
                else
                {
                    RecordedSale sale = (RecordedSale) record;
                    cardsPanel.add(new RecordedSaleCard(sale, itemManager,
                        () -> { if (!config.previewData()) deleteSale(sale); },
                        () -> { if (!config.previewData()) editSaleNote(sale); }));
                }
                cardsPanel.add(Box.createVerticalStrut(10));
            }
        }

        cardsPanel.revalidate();
        cardsPanel.repaint();
        revalidate();
        repaint();
    }

    /**
     * The existing TransactionCard constructs its icon before the asynchronous
     * item sprite necessarily finishes loading. Bind the sprite to that same
     * label so RuneLite repaints it as soon as it is ready.
     *
     * This avoids changing the established card layout or interaction logic.
     */
    private void bindPurchaseIcon(TransactionCard card, int itemId)
    {
        JLabel iconLabel = findItemIconLabel(card);
        if (iconLabel == null)
        {
            return;
        }

        AsyncBufferedImage image = itemManager.getImage(itemId);
        if (image != null)
        {
            image.addTo(iconLabel);
        }
    }

    private JLabel findItemIconLabel(Container container)
    {
        // TransactionCard puts its icon in BorderLayout.WEST.
        if (container.getLayout() instanceof BorderLayout)
        {
            BorderLayout layout = (BorderLayout) container.getLayout();
            Component west = layout.getLayoutComponent(BorderLayout.WEST);
            if (west instanceof JLabel && ((JLabel) west).getIcon() instanceof ImageIcon)
            {
                return (JLabel) west;
            }
        }

        for (Component component : container.getComponents())
        {
            if (component instanceof JLabel
                && ((JLabel) component).getIcon() instanceof ImageIcon)
            {
                return (JLabel) component;
            }
            if (component instanceof Container)
            {
                JLabel found = findItemIconLabel((Container) component);
                if (found != null)
                {
                    return found;
                }
            }
        }
        return null;
    }

    private boolean matchesFilter(
            TradeTransaction transaction,
            String filter)
    {
        if (filter == null || filter.equals("All trades"))
        {
            return true;
        }

        switch (filter)
        {
            case "Open":
                return transaction.getStatus()
                        == TradeTransaction.Status.OPEN;

            case "Completed":
                return transaction.getStatus()
                        == TradeTransaction.Status.COMPLETED;

            case "Canceled":
                return transaction.getStatus()
                        == TradeTransaction.Status.CANCELED;

            default:
                return true;
        }
    }

    private void cancelTrade(TradeTransaction transaction)
    {
        int answer = JOptionPane.showConfirmDialog(
                this,
                "Cancel tracking for " + transaction.getItemName() + "?\n\n"
                        + "The record will remain in history, but its values\n"
                        + "will be excluded from the overview.\n"
                        + "You can restore it later.",
                "Cancel trade",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (answer == JOptionPane.YES_OPTION)
        {
            transaction.cancel();
            persist();
            refresh();
        }
    }

    private void restoreTrade(TradeTransaction transaction)
    {
        transaction.restore();
        persist();
        refresh();
    }

    private void deleteTrade(TradeTransaction transaction)
    {
        int answer = JOptionPane.showConfirmDialog(
                this,
                "Permanently delete this " + transaction.getItemName()
                        + " trade?\n\nThis cannot be undone.",
                "Remove from history",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (answer == JOptionPane.YES_OPTION)
        {
            transactions.remove(transaction);
            persist();
            refresh();
        }
    }

    private void deleteItemTrades(int itemId, String itemName)
    {
        long count = transactions.stream().filter(t -> t.getItemId() == itemId).count();
        if (count == 0) return;
        int answer = JOptionPane.showConfirmDialog(this,
            "Permanently delete all " + count + " recorded purchases for " + itemName
                + "?\n\nThis cannot be undone.",
            "Remove combined item", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer == JOptionPane.YES_OPTION)
        {
            transactions.removeIf(t -> t.getItemId() == itemId);
            persist();
            refresh();
        }
    }

    private void clearHistory()
    {
        if (transactions.isEmpty() && recordedSales.isEmpty())
        {
            JOptionPane.showMessageDialog(
                    this,
                    "The transaction history is already empty.",
                    "Trade Ledger",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        int answer = JOptionPane.showConfirmDialog(
                this,
                "Delete all " + (transactions.size() + recordedSales.size())
                        + " transaction records?\n\n"
                        + "This cannot be undone.",
                "Clear all history",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (answer == JOptionPane.YES_OPTION)
        {
            transactions.clear();
            recordedSales.clear();
            persist();
            refresh();
        }
    }

    private void editNote(TradeTransaction transaction)
    {
        String newNote = JOptionPane.showInputDialog(
                this,
                "Note for " + transaction.getItemName() + ":",
                transaction.getNote()
        );

        if (newNote != null)
        {
            transaction.setNote(newNote);
            persist();
            refreshCards();
        }
    }

    private void manageTrade(TradeTransaction trade, String action)
    {
        if (config.previewData())
        {
            JOptionPane.showMessageDialog(this, "Preview records cannot be modified.");
            return;
        }
        if (config.cardMode() == TradeLedgerConfig.CardMode.AVERAGE)
        {
            if ("delete".equals(action))
            {
                deleteItemTrades(trade.getItemId(), trade.getItemName());
            }
            else
            {
                JOptionPane.showMessageDialog(this,
                    "Switch to Distinct mode to edit individual transactions.");
            }
            return;
        }
        switch (action)
        {
            case "cancel": cancelTrade(trade); break;
            case "restore": restoreTrade(trade); break;
            case "delete": deleteTrade(trade); break;
            case "note": editNote(trade); break;
            default: break;
        }
    }

    private TradeTransaction aggregate(List<TradeTransaction> group)
    {
        TradeTransaction first = group.get(0);
        long qty = 0, cost = 0, sold = 0, gross = 0, tax = 0;
        LocalDateTime earliest = first.getBoughtAt(), latest = first.getLastActivityAt(), lastSale = null;
        boolean allCanceled = true;
        for (TradeTransaction t : group)
        {
            qty += t.getQuantityBought(); cost += t.getTotalCost(); sold += t.getQuantitySold();
            gross += t.getSaleRevenue(); tax += t.getSaleTax();
            if (t.getBoughtAt().isBefore(earliest)) earliest = t.getBoughtAt();
            if (t.getLastActivityAt().isAfter(latest)) latest = t.getLastActivityAt();
            if (t.getLastSoldAt() != null && (lastSale == null || t.getLastSoldAt().isAfter(lastSale))) lastSale = t.getLastSoldAt();
            if (t.getStatus() != TradeTransaction.Status.CANCELED) allCanceled = false;
        }
        if (qty > Integer.MAX_VALUE || sold > Integer.MAX_VALUE)
        {
            throw new IllegalStateException("Aggregated quantity exceeds supported size");
        }
        TradeTransaction summary = new TradeTransaction(first.getItemId(), first.getItemName(),
            (int) qty, (int) (cost / qty), cost, earliest);
        summary.restoreRecordedState((int) sold, gross, tax, lastSale, latest, allCanceled, "");
        List<TradeTransaction.SaleBatch> batches = new ArrayList<>();
        boolean complete = true;
        for (TradeTransaction t : group)
        {
            if (t.getSaleBatches().isEmpty() && t.getQuantitySold() > 0)
            {
                complete = false;
            }
            batches.addAll(t.getSaleBatches());
        }
        if (complete) summary.restoreSaleBatches(batches);
        return summary;
    }

    /**
     * Each recorded purchase represents a completed buy order. Sale updates are
     * merged only when they belong to the same GE sell order and have the same
     * unit price. Legacy batches without an order ID are kept separate to avoid
     * claiming unrelated fills belong to the same offer.
     */
    private void showItemHistory(int itemId)
    {
        if (showingDetails) return;
        List<TradeTransaction> related = new ArrayList<>();
        for (TradeTransaction transaction : currentTrades())
        {
            if (transaction.getItemId() == itemId) related.add(transaction);
        }
        if (related.isEmpty()) return;

        showingDetails = true;
        String itemName = related.get(0).getItemName();
        List<HistoryLine> lines = new ArrayList<>();
        for (TradeTransaction transaction : related)
        {
            lines.add(new HistoryLine(transaction.getBoughtAt(), false,
                transaction.getQuantityBought(), transaction.getTotalCost(), 0,
                transaction.getNote(), "buy:" + transaction.getRecordId()));
            for (TradeTransaction.SaleBatch batch : transaction.getSaleBatches())
            {
                // A missing offer ID cannot safely be grouped across separate fills.
                String id = batch.getOrderId();
                lines.add(new HistoryLine(batch.getTimestamp(), true,
                    batch.getQuantity(), batch.getGross(), batch.getTax(), "",
                    id == null || id.isEmpty() ? "legacy:" + java.util.UUID.randomUUID() : "sell:" + id));
            }
            if (transaction.getQuantitySold() > 0 && transaction.getSaleBatches().isEmpty())
            {
                lines.add(new HistoryLine(transaction.getLastSoldAt() == null
                    ? transaction.getLastActivityAt() : transaction.getLastSoldAt(), true,
                    transaction.getQuantitySold(), transaction.getSaleRevenue(),
                    transaction.getSaleTax(), "Older record: exact fills unavailable",
                    "legacy:" + transaction.getRecordId()));
            }
        }
        for (RecordedSale recorded : currentSales())
        {
            HistoryTrade trade = recorded.getTrade();
            if (trade.getItemId() == itemId)
            {
                lines.add(new HistoryLine(trade.getRecordedAt(), true, trade.getQuantity(),
                    trade.getGrossAmount(), trade.getTax(), "Unmatched sale",
                    "unmatched:" + java.util.UUID.randomUUID()));
            }
        }

        // Only merge adjacent events with the same direction AND exact unit
        // price. A batch containing multiple execution prices is never
        // merged with a single-price batch, since its component prices are
        // not recoverable from the GE cumulative total.
        lines.sort(Comparator.comparing((HistoryLine line) -> line.time));
        List<HistoryLine> grouped = new ArrayList<>();
        HistoryLine previous = null;
        for (HistoryLine line : lines)
        {
            boolean exactPrevious = previous != null && previous.quantity > 0
                && previous.gross % previous.quantity == 0;
            boolean exactCurrent = line.quantity > 0 && line.gross % line.quantity == 0;
            if (previous != null && previous.sale == line.sale
                && exactPrevious && exactCurrent
                && previous.gross / previous.quantity == line.gross / line.quantity)
            {
                previous.quantity += line.quantity;
                previous.gross += line.gross;
                previous.tax += line.tax;
                if (line.time.isAfter(previous.time)) previous.time = line.time;
            }
            else
            {
                grouped.add(line);
                previous = line;
            }
        }
        grouped.sort(Comparator.comparing((HistoryLine line) -> line.time).reversed());

        removeAll();
        JButton back = new JButton("< Back to ledger");
        back.setAlignmentX(LEFT_ALIGNMENT);
        back.addActionListener(event -> restoreMainView());
        add(back);
        add(Box.createVerticalStrut(10));
        JLabel heading = createSectionTitle(itemName + " history");
        add(heading);
        add(Box.createVerticalStrut(10));
        if (grouped.isEmpty()) add(createSectionTitle("No recorded trades"));
        for (HistoryLine line : grouped)
        {
            add(createHistoryRow(line, itemId));
            add(Box.createVerticalStrut(6));
        }
        revalidate();
        repaint();
    }

    private JPanel createHistoryRow(HistoryLine line, int itemId)
    {
        Color gold = new Color(255, 184, 63);
        Color muted = new Color(185, 176, 156);
        Color directionColor = line.sale ? HISTORY_SOLD : HISTORY_BOUGHT;
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
        row.setBackground(new Color(48, 48, 48));
        row.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(22, 22, 22)),
            BorderFactory.createEmptyBorder(9, 8, 10, 8)));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 180));

        JLabel action = new JLabel((line.sale ? "\u2b06 Sold" : "\u2b07 Bought")
            + "  x " + formatNumber(line.quantity));
        action.setForeground(directionColor);
        TradeLedgerFonts.bold(action);
        action.setAlignmentX(LEFT_ALIGNMENT);
        row.add(action);
        row.add(Box.createVerticalStrut(5));

        // Item icon occupies the left column beside all the financial
        // details and timestamp, rather than stealing space from the title.
        JPanel details = new JPanel(new BorderLayout(8, 0));
        details.setOpaque(false);
        details.setAlignmentX(LEFT_ALIGNMENT);
        JLabel itemIcon = new JLabel();
        itemIcon.setHorizontalAlignment(SwingConstants.CENTER);
        itemIcon.setVerticalAlignment(SwingConstants.CENTER);
        itemIcon.setPreferredSize(new Dimension(48, 52));
        itemIcon.setMinimumSize(new Dimension(48, 52));
        AsyncBufferedImage itemImage = itemManager.getImage(itemId);
        if (itemImage != null) itemImage.addTo(itemIcon);
        details.add(itemIcon, BorderLayout.WEST);

        JPanel amounts = new JPanel();
        amounts.setOpaque(false);
        amounts.setLayout(new BoxLayout(amounts, BoxLayout.Y_AXIS));
        long net = line.gross - line.tax;
        JLabel netLabel = new JLabel(formatNumber(net) + " gp");
        netLabel.setForeground(gold);
        TradeLedgerFonts.bold(netLabel);
        netLabel.setAlignmentX(LEFT_ALIGNMENT);
        amounts.add(netLabel);

        if (line.tax > 0)
        {
            JLabel taxLabel = new JLabel("(" + formatNumber(line.gross)
                + " - " + formatNumber(line.tax) + ")");
            taxLabel.setForeground(muted);
            TradeLedgerFonts.regular(taxLabel);
            taxLabel.setAlignmentX(LEFT_ALIGNMENT);
            amounts.add(taxLabel);
        }

        // Show an exact unit price when known; otherwise show the rounded
        // quantity-weighted average, clearly marked as approximate.
        boolean exactPrice = line.quantity > 0 && line.gross % line.quantity == 0;
        long unitPrice = line.quantity > 0
            ? Math.round((double) line.gross / line.quantity) : 0;
        JLabel price = new JLabel("= " + (exactPrice ? "" : "~")
            + formatNumber(unitPrice) + " ea");
        price.setForeground(gold);
        TradeLedgerFonts.regular(price);
        price.setAlignmentX(LEFT_ALIGNMENT);
        amounts.add(price);
        amounts.add(Box.createVerticalStrut(5));

        JLabel date = new JLabel(line.time.format(DATE_FORMAT));
        date.setForeground(muted);
        TradeLedgerFonts.regular(date);
        date.setAlignmentX(LEFT_ALIGNMENT);
        amounts.add(date);
        if (!line.note.isEmpty())
        {
            JLabel note = new JLabel("<html>" + escapeHistoryText(line.note) + "</html>");
            note.setForeground(muted);
            TradeLedgerFonts.regular(note);
            note.setAlignmentX(LEFT_ALIGNMENT);
            amounts.add(note);
        }
        details.add(amounts, BorderLayout.CENTER);
        row.add(details);
        return row;
    }

    private String escapeHistoryText(String value)
    {
        return value.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static final class HistoryLine
    {
        private LocalDateTime time;
        private final boolean sale;
        private int quantity;
        private long gross;
        private long tax;
        private final String note;
        private final String orderId;

        private HistoryLine(LocalDateTime time, boolean sale, int quantity,
                            long gross, long tax, String note, String orderId)
        {
            this.time = time;
            this.sale = sale;
            this.quantity = quantity;
            this.gross = gross;
            this.tax = tax;
            this.note = note == null ? "" : note;
            this.orderId = orderId;
        }
    }

    private void restoreMainView()
    {
        removeAll();
        for (Component component : mainComponents) add(component);
        showingDetails = false;
        refresh();
        revalidate(); repaint();
    }

    private void createPreviewData()
    {
        LocalDateTime now = LocalDateTime.now().minusDays(3);
        TradeTransaction a = demo(9144, "Adamant bolts", 11000, 90, now);
        a.recordSale(5000, 105, 10000, now.plusHours(3));
        a.recordSale(6000, 110, 12000, now.plusHours(5));
        demo(9144, "Adamant bolts", 11000, 95, now.plusDays(1));
        TradeTransaction c = demo(9144, "Adamant bolts", 11000, 100, now.plusDays(2));
        c.recordSale(3000, 90, 3000, now.plusDays(2).plusHours(2));
        TradeTransaction d = demo(4207, "Crystal armour seed", 1, 4600000, now);
        d.recordSale(1, 5000000, 100000, now.plusDays(1));
        TradeTransaction e = demo(2452, "Antifire potion(4)", 2000, 580, now.plusHours(2));
        e.cancel();
        demo(2349, "Bronze bar", 100, 150, now.plusDays(2));
        TradeTransaction f = demo(877, "Bronze bolts", 5000, 15, now.plusHours(1));
        f.recordSale(5000, 12, 0, now.plusDays(1));
        demo(877, "Bronze bolts", 2000, 13, now.plusDays(2));
        HistoryTrade unmatched = new HistoryTrade(HistoryTrade.Kind.SOLD, 554, "Fire rune", 1000,
            5000, 5000, 0, now.plusDays(1));
        previewSales.add(new RecordedSale(unmatched));
    }

    private TradeTransaction demo(int id, String name, int qty, int price, LocalDateTime time)
    {
        TradeTransaction t = new TradeTransaction(id, name, qty, price, time);
        previewTransactions.add(t);
        return t;
    }

    public void recordHistoryTrade(HistoryTrade trade)
    {
        if (config.previewData())
        {
            JOptionPane.showMessageDialog(this, "Disable developer preview to record real trades.");
            return;
        }

        if (trade.getKind() == HistoryTrade.Kind.BOUGHT)
        {
            int averagePrice = (int) Math.min(Integer.MAX_VALUE,
                trade.getNetAmount() / trade.getQuantity());
            TradeTransaction transaction = new TradeTransaction(
                trade.getItemId(), trade.getItemName(), trade.getQuantity(),
                averagePrice, trade.getNetAmount(), trade.getRecordedAt());
            transaction.setSourceKey(trade.getSignature());
            transactions.add(transaction);
        }
        else
        {
            recordedSales.add(new RecordedSale(trade));
        }
        filterBox.setSelectedItem("All trades");
        persist();
        refresh();
    }

    private void deleteSale(RecordedSale sale)
    {
        int answer = JOptionPane.showConfirmDialog(this,
            "Remove this " + sale.getTrade().getItemName() + " sale from history?",
            "Remove sale", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer == JOptionPane.YES_OPTION)
        {
            recordedSales.remove(sale);
            persist();
            refresh();
        }
    }

    private void editSaleNote(RecordedSale sale)
    {
        String note = JOptionPane.showInputDialog(this,
            "Note for " + sale.getTrade().getItemName() + ":", sale.getNote());
        if (note != null)
        {
            sale.setNote(note);
            persist();
            refreshCards();
        }
    }

    private void persist()
    {
        storage.save(transactions, recordedSales);
    }

    private String formatNumber(long number)
    {
        return String.format(Locale.US, "%,d", number);
    }

    private String formatGp(long amount)
    {
        return formatNumber(amount) + " GP";
    }

    private String formatSignedGp(long amount)
    {
        return (amount >= 0 ? "+" : "") + formatGp(amount);
    }
}


