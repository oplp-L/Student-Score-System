package com.ssms.service;

import com.ssms.dao.CourseDao;
import com.ssms.dao.ScoreDao;
import com.ssms.dao.ScoreLogDao;
import com.ssms.dao.StudentDao;
import com.ssms.model.Course;
import com.ssms.model.Score;
import com.ssms.model.Student;
import com.ssms.util.ScoreRule;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.*;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;

/**
 * Excel 导入导出工具 v2.0（Apache POI）。
 *
 * <p>导出：12 列成绩单（含考试类型 / 平时 / 期末 / 总评）；导入模板改为
 * “学号 / 平时 / 期末”三列，总评由系统按课程权重自动计算。</p>
 *
 * <p>导入逐行校验：① 学号存在；② 平时 / 期末均为 0-100 的数值（复用 ScoreRule）；
 * ③ 文件内学号不重复。合法行写库并写入审计表，失败行记入 {@link ImportResult}。</p>
 */
public class ExcelUtil {

    private static final int COL_STUDENT_NO = 0;
    private static final int COL_REGULAR    = 1;
    private static final int COL_FINAL      = 2;

    private final StudentDao studentDao = new StudentDao();
    private final ScoreDao scoreDao = new ScoreDao();
    private final CourseDao courseDao = new CourseDao();
    private final ScoreLogDao logDao = new ScoreLogDao();

    // ------------------------------------------------------------------
    // 导出
    // ------------------------------------------------------------------

    /** 把成绩列表导出为 12 列 Excel 成绩单 */
    public void exportScores(java.util.List<Score> scores, File file) throws IOException {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("成绩单");
            String[] headers = {"学号", "姓名", "班级", "学期", "课程编号", "课程名称",
                                "学分", "考试类型", "平时成绩", "期末成绩", "总评", "任课教师"};
            writeHeader(wb, sheet, headers, new int[]{14, 10, 12, 13, 12, 22, 8, 10, 10, 10, 9, 11});

            int r = 1;
            for (Score sc : scores) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(nvl(sc.getStudentNo()));
                row.createCell(1).setCellValue(nvl(sc.getStudentName()));
                row.createCell(2).setCellValue(nvl(sc.getClassName()));
                row.createCell(3).setCellValue(nvl(sc.getTerm()));
                row.createCell(4).setCellValue(nvl(sc.getCourseNo()));
                row.createCell(5).setCellValue(nvl(sc.getCourseName()));
                row.createCell(6).setCellValue(sc.getCredit() == null ? "" : sc.getCredit().toPlainString());
                row.createCell(7).setCellValue(nvl(sc.getExamType()));
                row.createCell(8).setCellValue(sc.getRegular() == null ? "" : sc.getRegular().toPlainString());
                row.createCell(9).setCellValue(sc.getFinalScore() == null ? "" : sc.getFinalScore().toPlainString());
                row.createCell(10).setCellValue(sc.getTotal() == null ? "" : sc.getTotal().toPlainString());
                row.createCell(11).setCellValue(nvl(sc.getTeacherName()));
            }
            try (OutputStream os = new FileOutputStream(file)) {
                wb.write(os);
            }
        }
    }

    /**
     * 生成批量导入模板：A 学号 / B 平时 / C 期末，D 列说明。
     */
    public void exportTemplate(File file, String courseName, String term) throws IOException {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("导入模板");
            writeHeader(wb, sheet, new String[]{"学号", "平时成绩", "期末成绩", "说明"},
                    new int[]{18, 11, 11, 52});
            sheet.createRow(1).createCell(3).setCellValue("课程：" + courseName + "；学期：" + term);
            sheet.createRow(2).createCell(3).setCellValue("总评 = 平时×权重 + 期末×(1-权重)，由系统按课程设置自动计算");
            try (OutputStream os = new FileOutputStream(file)) {
                wb.write(os);
            }
        }
    }

    /** 写表头：加粗、灰底、居中，并设置列宽 */
    private void writeHeader(Workbook wb, Sheet sheet, String[] headers, int[] widths) {
        CellStyle headStyle = wb.createCellStyle();
        Font headFont = wb.createFont();
        headFont.setBold(true);
        headStyle.setFont(headFont);
        headStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headStyle.setAlignment(HorizontalAlignment.CENTER);

        Row head = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = head.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headStyle);
            sheet.setColumnWidth(i, widths[i] * 256);
        }
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }

    // ------------------------------------------------------------------
    // 导入
    // ------------------------------------------------------------------

    /**
     * 从 Excel 批量导入成绩（第 1 行表头，A 学号 / B 平时 / C 期末）。
     * 导入的考试类型固定为“期末”。合法行写库并写审计，失败行记入明细。
     */
    public ImportResult importScores(File file, int courseId, String term, String operator)
            throws IOException {
        ImportResult result = new ImportResult();
        Set<String> seenNos = new HashSet<>();

        Course course;
        try {
            course = courseDao.findById(courseId);
        } catch (SQLException e) {
            result.addFailure(0, "课程查询失败：" + e.getMessage());
            return result;
        }
        if (course == null) {
            result.addFailure(0, "课程不存在");
            return result;
        }
        try (InputStream in = new FileInputStream(file);
             Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getNumberOfSheets() > 0 ? wb.getSheetAt(0) : null;
            if (sheet == null || sheet.getPhysicalNumberOfRows() <= 1) {
                result.addFailure(0, "文件中没有可导入的数据");
                return result;
            }
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {   // 第 0 行是表头
                Row row = sheet.getRow(r);
                if (row == null) continue;
                String studentNo = readString(row.getCell(COL_STUDENT_NO));
                String regularText = readString(row.getCell(COL_REGULAR));
                String finalText = readString(row.getCell(COL_FINAL));
                int line = r + 1;
                if (studentNo.isEmpty() && regularText.isEmpty() && finalText.isEmpty()) continue;

                if (studentNo.isEmpty()) {
                    result.addFailure(line, "学号为空");
                    continue;
                }
                Student st = null;
                try {
                    st = studentDao.findByNo(studentNo);
                } catch (SQLException e) {
                    result.addFailure(line, "查询学号失败：" + e.getMessage());
                    continue;
                }
                if (st == null) {
                    result.addFailure(line, "学号 " + studentNo + " 不存在");
                    continue;
                }
                Integer studentId = st.getId();
                if (!seenNos.add(studentNo)) {
                    result.addFailure(line, "学号 " + studentNo + " 在文件中重复出现");
                    continue;
                }
                BigDecimal regular, finalScore;
                try {
                    regular = ScoreRule.parse(regularText);
                    finalScore = ScoreRule.parse(finalText);
                } catch (IllegalArgumentException e) {
                    result.addFailure(line, e.getMessage());
                    continue;
                }
                BigDecimal total = TeacherService.calcTotal(regular, finalScore,
                        course.getRegularRatio());
                try {
                    Score old = scoreDao.findFinalRow(studentId, courseId, term);
                    scoreDao.upsert(studentId, courseId, term, "期末", regular, finalScore, total);
                    if (old == null) {
                        logDao.write(scoreIdOf(studentId, courseId, term), operator, "录入",
                                studentNo, st.getName(), course.getName(), term,
                                "（无）", fmt(regular, finalScore, total));
                    } else if (changed(old.getRegular(), regular) || changed(old.getFinalScore(), finalScore)
                            || changed(old.getTotal(), total)) {
                        logDao.write(scoreIdOf(studentId, courseId, term), operator, "修改",
                                studentNo, st.getName(), course.getName(), term,
                                fmt(old.getRegular(), old.getFinalScore(), old.getTotal()),
                                fmt(regular, finalScore, total));
                    }
                    result.incSuccess();
                } catch (SQLException e) {
                    result.addFailure(line, "写库失败：" + e.getMessage());
                }
            }
        }
        return result;
    }

    private boolean changed(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) return false;
        if (a == null || b == null) return true;
        return a.compareTo(b) != 0;
    }

    private String fmt(BigDecimal reg, BigDecimal fin, BigDecimal total) {
        return "平时 " + (reg == null ? "-" : reg.toPlainString())
                + "，期末 " + (fin == null ? "-" : fin.toPlainString())
                + "，总评 " + (total == null ? "-" : total.toPlainString());
    }

    private int scoreIdOf(int studentId, int courseId, String term) throws SQLException {
        Score row = scoreDao.findFinalRow(studentId, courseId, term);
        return row == null ? 0 : row.getId();
    }

    /** 单元格统一按字符串读取（整数型数值去掉小数点） */
    private String readString(Cell cell) {
        if (cell == null) return "";
        switch (cell.getCellType()) {
            case STRING:  return cell.getStringCellValue().trim();
            case NUMERIC:
                double v = cell.getNumericCellValue();
                if (v == Math.rint(v)) return String.valueOf((long) v);
                return String.valueOf(v);
            case FORMULA: return cell.getCellFormula().trim();
            case BOOLEAN: return String.valueOf(cell.getBooleanCellValue());
            default:      return "";
        }
    }
}
