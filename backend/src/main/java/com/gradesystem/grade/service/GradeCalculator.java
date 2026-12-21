package com.gradesystem.grade.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** 成绩计算唯一权威实现：四舍五入、异常标记、绩点与及格率均在此定义。 */
public final class GradeCalculator {
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private GradeCalculator() { }
    public static BigDecimal compute(BigDecimal usual, BigDecimal midterm, BigDecimal finalScore, BigDecimal usualRatio, BigDecimal midtermRatio, BigDecimal finalRatio, String mark) {
        validateRange(usual,"平时成绩"); validateRange(midterm,"期中成绩"); validateRange(finalScore,"期末成绩"); validateRatios(usualRatio,midtermRatio,finalRatio);
        String m = mark == null || mark.isBlank() ? "NORMAL" : mark;
        if (!List.of("NORMAL","ABSENT","DEFERRED","CHEAT").contains(m)) throw new IllegalArgumentException("成绩标记不合法");
        if ("ABSENT".equals(m) || "CHEAT".equals(m)) return new BigDecimal("0.00");
        if ("DEFERRED".equals(m)) return null;
        if (usual == null) throw new IllegalArgumentException("正常成绩必须填写平时成绩");
        if (midtermRatio.signum() > 0 && midterm == null) throw new IllegalArgumentException("当前教学班期中占比大于 0，必须填写期中成绩");
        if (finalScore == null) throw new IllegalArgumentException("正常成绩必须填写期末成绩");
        BigDecimal mid = midterm == null ? BigDecimal.ZERO : midterm;
        BigDecimal sum = usual.multiply(usualRatio).add(mid.multiply(midtermRatio)).add(finalScore.multiply(finalRatio)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        return sum;
    }
    public static void validateRange(BigDecimal v,String name){ if(v!=null && (v.signum()<0 || v.compareTo(HUNDRED)>0)) throw new IllegalArgumentException(name+"必须在 0-100 之间"); }
    public static void validateRatios(BigDecimal u,BigDecimal m,BigDecimal f){ if(u==null||m==null||f==null) throw new IllegalArgumentException("成绩比例不能为空"); for(BigDecimal v:List.of(u,m,f)){if(v.signum()<0||v.compareTo(HUNDRED)>0)throw new IllegalArgumentException("成绩比例必须在 0-100 之间");} if(u.add(m).add(f).compareTo(HUNDRED)!=0) throw new IllegalArgumentException("平时、期中、期末比例之和必须为 100%"); }
    public static BigDecimal gradePoint(BigDecimal total){ if(total==null)return null; double t=total.doubleValue(); if(t>=90)return new BigDecimal("4.0"); if(t>=85)return new BigDecimal("3.7"); if(t>=82)return new BigDecimal("3.3"); if(t>=78)return new BigDecimal("3.0"); if(t>=75)return new BigDecimal("2.7"); if(t>=72)return new BigDecimal("2.3"); if(t>=68)return new BigDecimal("2.0"); if(t>=64)return new BigDecimal("1.5"); if(t>=60)return new BigDecimal("1.0"); return BigDecimal.ZERO; }
    /** 返回 {加权绩点, 参与绩点计算的学分, 加权平均分}；缓考与未出成绩不计入。 */
    public static GpaResult gpa(List<GpaItem> items){ BigDecimal pts=new BigDecimal("0"); BigDecimal credits=BigDecimal.ZERO; BigDecimal weighted=new BigDecimal("0"); for(GpaItem i:items){ if(i.total()==null)continue; BigDecimal c=i.credit()==null?BigDecimal.ZERO:i.credit(); pts=pts.add(gradePoint(i.total()).multiply(c)); weighted=weighted.add(i.total().multiply(c)); credits=credits.add(c); } BigDecimal gpa=credits.signum()==0?BigDecimal.ZERO:pts.divide(credits,2,RoundingMode.HALF_UP); BigDecimal avg=credits.signum()==0?BigDecimal.ZERO:weighted.divide(credits,2,RoundingMode.HALF_UP); return new GpaResult(gpa,credits,avg); }
    public record GpaItem(BigDecimal credit,BigDecimal total){ } public record GpaResult(BigDecimal gpa,BigDecimal earnedCredits,BigDecimal weightedAverage){ }
}