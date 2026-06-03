package com.library.smsconsumer;

public class Config {
    // Your backend base URL — change to your server's IP
    // e.g. "http://192.168.1.100:7022/api"
    public static final String BASE_URL    = "http://3.109.125.72/api";

    // Admin credentials — used to get a fresh token before each run
    public static final String USERNAME    = "admin";
    public static final String PASSWORD    = "Admin@Pathway";

    // Derived URLs
    public static final String LOGIN_URL     = BASE_URL + "/Auth/login";
    public static final String DASHBOARD_URL = BASE_URL + "/Dashboard";

    // Alarm time — 8 AM IST
    public static final int ALARM_HOUR   = 8;
    public static final int ALARM_MINUTE = 0;
}