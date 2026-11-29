package ru.mcclicker;

interface IClickService {
    void clickMouse(int x, int y, int holdMs);
    boolean isReady();
    String lastError();
    void destroy();
}
