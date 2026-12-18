package com.fitslot.dto;

import java.util.List;

public class MonthlyReportResponse {
  private String month;
  private List<MonthlyReportCategoryItem> items;
  private int totalCheckedIn;
  private int totalCancelled;
  private long totalRevenue;

  public MonthlyReportResponse(
      String month,
      List<MonthlyReportCategoryItem> items,
      int totalCheckedIn,
      int totalCancelled,
      long totalRevenue) {
    this.month = month;
    this.items = items;
    this.totalCheckedIn = totalCheckedIn;
    this.totalCancelled = totalCancelled;
    this.totalRevenue = totalRevenue;
  }

  public String getMonth() { return month; }
  public List<MonthlyReportCategoryItem> getItems() { return items; }
  public int getTotalCheckedIn() { return totalCheckedIn; }
  public int getTotalCancelled() { return totalCancelled; }
  public long getTotalRevenue() { return totalRevenue; }
}
