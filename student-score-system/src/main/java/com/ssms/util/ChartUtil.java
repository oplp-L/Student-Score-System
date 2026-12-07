package com.ssms.util;

import com.ssms.ui.theme.Theme;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.StandardChartTheme;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.StandardPieSectionLabelGenerator;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PiePlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.LineAndShapeRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;

import java.awt.*;
import java.util.Map;

/**
 * 图表工具：统一 JFreeChart 的中文字体与深色主题，
 * 并提供成绩分析常用的折线图 / 柱状图 / 饼图构建方法。
 * 配色与界面主题一致（深色画布 + 电光蓝主色）。
 */
public class ChartUtil {

    /** 统一配色（与界面主题一致） */
    private static final Color MAIN    = Theme.ACCENT_HL;   // 主色（电光蓝）
    private static final Color WARNING = Theme.RED;         // 警示色（红）
    private static final Color GREEN   = Theme.GREEN;       // 通过色
    private static final Color PURPLE  = Theme.PURPLE;

    private ChartUtil() { }

    /** 设置全局中文深色主题（标题、坐标轴、图例均使用微软雅黑，避免中文乱码） */
    public static void applyChineseTheme() {
        StandardChartTheme theme = new StandardChartTheme("SSMS-Dark");
        theme.setExtraLargeFont(new Font("微软雅黑", Font.BOLD, 16));
        theme.setLargeFont(new Font("微软雅黑", Font.BOLD, 13));
        theme.setRegularFont(new Font("微软雅黑", Font.PLAIN, 13));
        theme.setSmallFont(new Font("微软雅黑", Font.PLAIN, 11));
        /* 深色背景与浅色文字 */
        theme.setChartBackgroundPaint(Theme.PANEL);
        theme.setPlotBackgroundPaint(Theme.PANEL);
        theme.setAxisLabelPaint(Theme.MUTED);
        theme.setTickLabelPaint(Theme.MUTED);
        theme.setLegendItemPaint(Theme.TEXT);
        theme.setItemLabelPaint(Theme.TEXT);
        theme.setRangeGridlinePaint(Theme.BORDER);
        theme.setDomainGridlinePaint(Theme.BORDER);
        ChartFactory.setChartTheme(theme);
    }

    /** 学期平均分趋势折线图：data 为 学期 -> 平均分 */
    public static JFreeChart trendLineChart(Map<String, Double> data, String title) {
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (Map.Entry<String, Double> e : data.entrySet()) {
            ds.addValue(e.getValue(), "平均分", e.getKey());
        }
        JFreeChart chart = ChartFactory.createLineChart(title, "学期", "平均分", ds,
                PlotOrientation.VERTICAL, true, true, false);
        CategoryPlot plot = chart.getCategoryPlot();
        LineAndShapeRenderer r = (LineAndShapeRenderer) plot.getRenderer();
        r.setSeriesPaint(0, MAIN);
        r.setSeriesShapesVisible(0, true);
        r.setSeriesStroke(0, new BasicStroke(2.5f));
        r.setDefaultItemLabelPaint(Theme.TEXT);
        r.setSeriesItemLabelsVisible(0, true);
        r.setSeriesItemLabelGenerator(0,
                new org.jfree.chart.labels.StandardCategoryItemLabelGenerator());
        NumberAxis range = (NumberAxis) plot.getRangeAxis();
        range.setAutoRangeIncludesZero(false);
        range.setLowerMargin(0.12);
        range.setUpperMargin(0.14);
        return chart;
    }

    /** 分数段分布柱状图：segments 依次为 [0,60) [60,70) [70,80) [80,90) [90,100] 的人数 */
    public static JFreeChart distributionBarChart(int[] segments, String title) {
        String[] labels = {"[0,60)", "[60,70)", "[70,80)", "[80,90)", "[90,100]"};
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (int i = 0; i < labels.length; i++) {
            ds.addValue(segments[i], "人数", labels[i]);
        }
        JFreeChart chart = ChartFactory.createBarChart(title, "分数段", "人数", ds,
                PlotOrientation.VERTICAL, false, true, false);
        CategoryPlot plot = chart.getCategoryPlot();
        /* 不及格段用警示色，其余段用主色 */
        BarRenderer r = (BarRenderer) plot.getRenderer();
        r.setSeriesPaint(0, MAIN);
        r.setBarPainter(new StandardBarPainter());
        r.setShadowVisible(false);
        r.setDefaultItemLabelsVisible(true);
        r.setDefaultItemLabelPaint(Theme.TEXT);
        r.setDefaultItemLabelGenerator(new org.jfree.chart.labels.StandardCategoryItemLabelGenerator());
        ((NumberAxis) plot.getRangeAxis()).setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        return chart;
    }

    /** 横向对比柱状图：data 为 类别 -> 平均分（纵轴固定 0-100，便于公平比较） */
    public static JFreeChart comparisonBarChart(Map<String, Double> data, String title,
                                                String categoryLabel) {
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (Map.Entry<String, Double> e : data.entrySet()) {
            ds.addValue(e.getValue(), "平均分", shorten(e.getKey(), 9));
        }
        JFreeChart chart = ChartFactory.createBarChart(title, categoryLabel, "平均分", ds,
                PlotOrientation.VERTICAL, false, true, false);
        CategoryPlot plot = chart.getCategoryPlot();
        BarRenderer r = (BarRenderer) plot.getRenderer();
        r.setSeriesPaint(0, MAIN);
        r.setBarPainter(new StandardBarPainter());
        r.setShadowVisible(false);
        r.setDefaultItemLabelsVisible(true);
        NumberAxis axis = (NumberAxis) plot.getRangeAxis();
        axis.setRange(0, 100);
        return chart;
    }

    /** 单科成绩柱状图：每根柱子上方显示分数，并绘制 60 分及格线 */
    public static JFreeChart courseScoreBarChart(Map<String, Double> data, String title) {
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (Map.Entry<String, Double> e : data.entrySet()) {
            ds.addValue(e.getValue(), "成绩", shorten(e.getKey(), 7));
        }
        JFreeChart chart = ChartFactory.createBarChart(title, "课程", "成绩", ds,
                PlotOrientation.VERTICAL, false, true, false);
        CategoryPlot plot = chart.getCategoryPlot();
        BarRenderer r = (BarRenderer) plot.getRenderer();
        r.setSeriesPaint(0, MAIN);
        r.setBarPainter(new StandardBarPainter());
        r.setShadowVisible(false);
        r.setDefaultItemLabelsVisible(true);
        NumberAxis axis = (NumberAxis) plot.getRangeAxis();
        axis.setRange(0, 100);
        /* 课程名已在上方 shorten() 为最多 7 字；斜排 45° 同时保证可读与不裁切 */
        plot.getDomainAxis().setCategoryLabelPositions(
                org.jfree.chart.axis.CategoryLabelPositions.UP_45);
        plot.getDomainAxis().setMaximumCategoryLabelLines(2);
        plot.getDomainAxis().setLowerMargin(0.06);
        plot.getDomainAxis().setUpperMargin(0.06);
        /* 及格线 */
        ValueMarker passLine = new ValueMarker(60, WARNING, new BasicStroke(1.5f));
        passLine.setLabel("及格线 60");
        passLine.setLabelFont(new Font("微软雅黑", Font.PLAIN, 11));
        passLine.setLabelPaint(WARNING);
        passLine.setLabelAnchor(org.jfree.chart.ui.RectangleAnchor.TOP_RIGHT);
        passLine.setLabelTextAnchor(org.jfree.chart.ui.TextAnchor.TOP_RIGHT);
        plot.addRangeMarker(passLine);
        return chart;
    }

    /** 饼图：data 为 类别 -> 数值，扇区上显示"类别：数量（占比）" */
    public static JFreeChart pieChart(Map<String, ? extends Number> data, String title) {
        DefaultPieDataset<String> ds = new DefaultPieDataset<>();
        for (Map.Entry<String, ? extends Number> e : data.entrySet()) {
            ds.setValue(e.getKey(), e.getValue().doubleValue());
        }
        JFreeChart chart = ChartFactory.createPieChart(title, ds, true, true, false);
        PiePlot plot = (PiePlot) chart.getPlot();
        plot.setLabelGenerator(new StandardPieSectionLabelGenerator("{0}：{1} 人（{2}）"));
        plot.setLabelFont(new Font("微软雅黑", Font.PLAIN, 12));
        plot.setLabelBackgroundPaint(new Color(0x21262D));
        plot.setLabelLinkPaint(Theme.MUTED);
        plot.setSectionPaint("管理员", WARNING);
        plot.setSectionPaint("教师", MAIN);
        plot.setSectionPaint("学生", GREEN);
        /* 图例背景透明，避免深色卡片上出现白条 */
        if (chart.getLegend() != null) {
            chart.getLegend().setBackgroundPaint(new Color(0, 0, 0, 0));
            chart.getLegend().setItemPaint(Theme.TEXT);
        }
        return chart;
    }

    /** 雷达图：学生各科成绩能力画像（SpiderWebPlot） */
    public static JFreeChart radarChart(Map<String, Double> data, String title) {
        org.jfree.data.category.DefaultCategoryDataset ds =
                new org.jfree.data.category.DefaultCategoryDataset();
        for (Map.Entry<String, Double> e : data.entrySet()) {
            ds.addValue(e.getValue(), "总评", e.getKey());
        }
        org.jfree.chart.plot.SpiderWebPlot plot =
                new org.jfree.chart.plot.SpiderWebPlot(ds);
        plot.setMaxValue(100);
        plot.setWebFilled(true);
        plot.setLabelFont(new Font("微软雅黑", Font.PLAIN, 12));
        /* 深色配套：雷达图默认是白底黑字，这里统一改成主题深色，
           否则会出现“一张白卡片”破坏整体观感 */
        plot.setBackgroundPaint(Theme.PANEL);
        plot.setOutlineVisible(false);
        plot.setLabelPaint(Theme.TEXT);
        plot.setAxisLinePaint(Theme.BORDER);
        plot.setWebFilled(true);
        plot.setSeriesPaint(0, new Color(0x58A6FF66, true));
        plot.setSeriesOutlinePaint(0, MAIN);
        plot.setSeriesOutlineStroke(0, new BasicStroke(2f));
        /* 留出边距，保证最外侧的类别名不被裁掉 */
        plot.setInteriorGap(0.16);
        plot.setAxisLineStroke(new BasicStroke(1f));
        JFreeChart chart = new JFreeChart(title,
                new Font("微软雅黑", Font.BOLD, 15), plot, false);
        chart.setBackgroundPaint(Theme.PANEL);
        chart.setBorderVisible(false);
        chart.getTitle().setPaint(Theme.TEXT);
        return chart;
    }

    /** 类别名过长时截断并加省略号，避免坐标轴标签互相挤压或显示不全 */
    private static String shorten(String text, int maxChars) {
        if (text == null) return "";
        return text.length() <= maxChars ? text : text.substring(0, maxChars) + "…";
    }

    /** 把图表包装成可缩放的面板（背景与卡片一致） */
    public static ChartPanel wrap(JFreeChart chart) {
        ChartPanel panel = new ChartPanel(chart);
        panel.setMouseWheelEnabled(true);
        panel.setBackground(Theme.PANEL);
        panel.setBorder(javax.swing.BorderFactory.createLineBorder(Theme.BORDER));
        /* 自带导出/打印右键菜单，演示时可放大查看 */
        panel.setDisplayToolTips(true);
        return panel;
    }
}
