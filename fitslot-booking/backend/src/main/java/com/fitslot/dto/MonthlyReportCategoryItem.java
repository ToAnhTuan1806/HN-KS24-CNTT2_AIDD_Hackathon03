package com.fitslot.dto;

import com.fitslot.model.ClassCategory;

public class MonthlyReportCategoryItem {
  private ClassCategory category;
  private int checkedInCount;
  private int cancelledCount;
  private long revenue;

  public MonthlyReportCategoryItem(ClassCategory category, int checkedInCount, int cancelledCount, long revenue) {
    this.category = category;
    this.checkedInCount = checkedInCount;
    this.cancelledCount = cancelledCount;
    this.revenue = revenue;
  }

  public ClassCategory getCategory() { return category; }
  public int getCheckedInCount() { return checkedInCount; }
  public int getCancelledCount() { return cancelledCount; }
  public long getRevenue() { return revenue; }
}
