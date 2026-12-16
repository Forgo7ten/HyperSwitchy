package com.lee.hyperswitchy;

interface IAssistantControl {
    void destroy() = 16777114;
    String readPower() = 1;
    void setPower(String action) = 2;
    String readAssistant() = 3;
    void setAssistant(String packageName) = 4;
    String popupMode(String packageName) = 5;
    void allowPopup(String packageName) = 6;
    boolean isHyperOS() = 7;
    String[] readProviders() = 8;
    void writeProviders(in String[] expected, in String[] selected) = 9;
    String batteryMode(String packageName) = 10;
}
