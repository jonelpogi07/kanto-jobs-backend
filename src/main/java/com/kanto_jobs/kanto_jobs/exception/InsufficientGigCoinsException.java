package com.kanto_jobs.kanto_jobs.exception;

public class InsufficientGigCoinsException extends RuntimeException {
    private final int currentBalance;
    private final int requiredAmount;

    public InsufficientGigCoinsException(int currentBalance, int requiredAmount) {
        super("Insufficient GigCoins: " + currentBalance + " available, " + requiredAmount + " required");
        this.currentBalance = currentBalance;
        this.requiredAmount = requiredAmount;
    }

    public int getCurrentBalance() { return currentBalance; }
    public int getRequiredAmount() { return requiredAmount; }
}
