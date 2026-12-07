package com.ssms.util;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * 通用 Excel 写出工具：把“行 × 列”的二维数据写入 .xlsx 文件，
 * 第一行作为表头加粗。学业预警名单等简单导出使用。
 */
public class SimpleExcel {

    /** data 第一行为表头；单元格对象支持 Number（写数值）与其他类型（写字符串） */
    public void write(List<List<Object>> data, java.io.File file) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("导出数据");
            CellStyleBuilder builder = new CellStyleBuilder(wb);
            for (int r = 0; r < data.size(); r++) {
                Row row = sheet.createRow(r);
                List<Object> line = data.get(r);
                for (int c = 0; c < line.size(); c++) {
                    Object v = line.get(c);
                    if (v == null) {
                        row.createCell(c).setBlank();
                    } else if (v instanceof Number) {
                        row.createCell(c).setCellValue(((Number) v).doubleValue());
                    } else {
                        row.createCell(c).setCellValue(v.toString());
                    }
                    if (r == 0) {
                        row.getCell(c).setCellStyle(builder.headerStyle());
                    }
                    sheet.setColumnWidth(c, 18 * 256);
                }
            }
            try (FileOutputStream os = new FileOutputStream(file)) {
                wb.write(os);
            }
        }
    }

    /** 表头样式（加粗灰底） */
    private static class CellStyleBuilder {
        private final XSSFWorkbook wb;
        private org.apache.poi.ss.usermodel.CellStyle style;

        CellStyleBuilder(XSSFWorkbook wb) {
            this.wb = wb;
        }

        org.apache.poi.ss.usermodel.CellStyle headerStyle() {
            if (style == null) {
                style = wb.createCellStyle();
                org.apache.poi.ss.usermodel.Font font = wb.createFont();
                font.setBold(true);
                style.setFont(font);
                style.setFillForegroundColor(
                        org.apache.poi.ss.usermodel.IndexedColors.GREY_25_PERCENT.getIndex());
                style.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);
                style.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            }
            return style;
        }
    }
}
