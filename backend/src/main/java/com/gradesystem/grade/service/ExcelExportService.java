package com.gradesystem.grade.service;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class ExcelExportService {
    public void exportScores(OutputStream out,List<Map<String,Object>> rows) throws IOException {
        try(SXSSFWorkbook wb=new SXSSFWorkbook(200)){
            wb.setCompressTempFiles(true); Sheet sh=wb.createSheet("成绩明细"); CellStyle head=headerStyle(wb); String[] heads={"序号","学期","教学班","课程代码","课程名称","学分","学号","姓名","平时","期中","期末","总评","绩点","标记","状态","教师"};
            Row hr=sh.createRow(0); for(int i=0;i<heads.length;i++)hr.createCell(i).setCellValue(heads[i]); hr.setHeightInPoints(24);
            int r=1; for(Map<String,Object> m:rows){ Row row=sh.createRow(r); row.createCell(0).setCellValue(r); row.createCell(1).setCellValue(str(m.get("semesterName"))); row.createCell(2).setCellValue(str(m.get("teachingClassCode"))); row.createCell(3).setCellValue(str(m.get("courseCode"))); row.createCell(4).setCellValue(str(m.get("courseName"))); row.createCell(5).setCellValue(num(m.get("credit"))); row.createCell(6).setCellValue(str(m.get("studentNo"))); row.createCell(7).setCellValue(str(m.get("studentName"))); row.createCell(8).setCellValue(num(m.get("usualScore"))); row.createCell(9).setCellValue(num(m.get("midtermScore"))); row.createCell(10).setCellValue(num(m.get("finalScore"))); row.createCell(11).setCellValue(num(m.get("totalScore"))); row.createCell(12).setCellValue(num(m.get("gradePoint"))); row.createCell(13).setCellValue(markName(m.get("mark"))); row.createCell(14).setCellValue(statusName(m.get("status"))); row.createCell(15).setCellValue(str(m.get("teacherName"))); r++; }
            int[] widths={8,26,22,12,26,8,16,12,10,10,10,10,8,10,10,12}; for(int i=0;i<widths.length;i++)sh.setColumnWidth(i,widths[i]*256); sh.createFreezePane(0,1); wb.write(out);
        }
    }
    public void exportStatistics(OutputStream out,List<Map<String,Object>> rows) throws IOException {
        try(SXSSFWorkbook wb=new SXSSFWorkbook(100)){
            Sheet sh=wb.createSheet("课程统计"); Row hr=sh.createRow(0); String[] heads={"序号","学期","课程代码","课程名称","教学班","教师","人数","平均分","最高分","最低分","及格人数","及格率"}; for(int i=0;i<heads.length;i++)hr.createCell(i).setCellValue(heads[i]); hr.setHeightInPoints(24);
            int r=1; for(Map<String,Object> m:rows){Row row=sh.createRow(r);row.createCell(0).setCellValue(r);row.createCell(1).setCellValue(str(m.get("semesterName")));row.createCell(2).setCellValue(str(m.get("courseCode")));row.createCell(3).setCellValue(str(m.get("courseName")));row.createCell(4).setCellValue(str(m.get("teachingClassCode")));row.createCell(5).setCellValue(str(m.get("teacherName")));row.createCell(6).setCellValue(num(m.get("studentCount")));row.createCell(7).setCellValue(num(m.get("avgScore")));row.createCell(8).setCellValue(num(m.get("maxScore")));row.createCell(9).setCellValue(num(m.get("minScore")));row.createCell(10).setCellValue(num(m.get("passCount")));row.createCell(11).setCellValue(str(m.get("passRate"))+"%");r++;}
            wb.write(out);
        }
    }
    private CellStyle headerStyle(Workbook wb){CellStyle s=wb.createCellStyle();Font f=wb.createFont();f.setBold(true);f.setColor(IndexedColors.WHITE.getIndex());s.setFont(f);s.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());s.setFillPattern(FillPatternType.SOLID_FOREGROUND);s.setAlignment(HorizontalAlignment.CENTER);return s;}
    private String str(Object o){return o==null?"":String.valueOf(o);} private double num(Object o){if(o==null)return 0;if(o instanceof BigDecimal b)return b.doubleValue();if(o instanceof Number n)return n.doubleValue();try{return Double.parseDouble(String.valueOf(o));}catch(Exception e){return 0;}}
    private String markName(Object o){return switch(str(o)){case "NORMAL"->"正常";case "ABSENT"->"缺考";case "DEFERRED"->"缓考";case "CHEAT"->"作弊";default->str(o);};} private String statusName(Object o){return switch(str(o)){case "DRAFT"->"草稿";case "SUBMITTED"->"待审核";case "APPROVED"->"已通过";case "REJECTED"->"已退回";default->str(o);};}
}