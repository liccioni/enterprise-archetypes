package dev.archetypes.money;

import dev.archetypes.common.Preconditions;
import java.time.Instant;
import java.util.Objects;

/**
 * Payment by a written order to a bank (§11.9.2, Table 11.8).
 *
 * @param accountName the name on the account the check draws on
 * @param accountNumber the account the check draws on
 * @param checkNumber the check's own number
 * @param payee who the check is made out to
 * @param dateWritten when it was written
 * @param bankName the bank holding the account
 * @param bankAddress the bank's address, as a single line
 * @param bankIdentificationNumber the bank's identifying code, such as a sort code
 */
public record Check(
        String accountName,
        String accountNumber,
        String checkNumber,
        String payee,
        Instant dateWritten,
        String bankName,
        String bankAddress,
        String bankIdentificationNumber)
        implements PaymentMethod {

    public Check {
        Preconditions.requireNonBlank(accountName, "accountName");
        Preconditions.requireNonBlank(accountNumber, "accountNumber");
        Preconditions.requireNonBlank(checkNumber, "checkNumber");
        Preconditions.requireNonBlank(payee, "payee");
        Objects.requireNonNull(dateWritten, "dateWritten");
        Preconditions.requireNonBlank(bankName, "bankName");
        Preconditions.requireNonBlank(bankAddress, "bankAddress");
        Preconditions.requireNonBlank(bankIdentificationNumber, "bankIdentificationNumber");
    }
}
