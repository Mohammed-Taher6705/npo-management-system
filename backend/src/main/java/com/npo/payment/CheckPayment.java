package com.npo.payment;

import java.util.Map;


/** Concrete Strategy: the donor pays with a bank check. */
public class CheckPayment implements IPaymentMethod {

    private String checkNo;
    private String bankName;

    public CheckPayment(String checkNo, String bankName) {
        this.checkNo = checkNo;
        this.bankName = bankName;
    }

    @Override
    public boolean pay(double amount) {
        return validate() && amount > 0;     // check accepted (clearing happens at the bank)
    }

    @Override
    public boolean refund(double amount) {
        return validate() && amount > 0;
    }

    @Override
    public boolean validate() {
        return checkNo != null && checkNo.matches("\\d+")
                && bankName != null && !bankName.trim().isEmpty();
    }

    @Override
    public Map<String, String> getDetails() {
        return Map.of("checkNo", checkNo, "bankName", bankName);
    }

    public String getCheckNo() { return checkNo; }
    public String getBankName() { return bankName; }
}
