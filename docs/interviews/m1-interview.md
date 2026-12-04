# M1 interview: ledger

My answers are recorded as I wrote them. Improved answers are written by Claude Code after review.

## Design questions before the build

### 1. A customer buys 0.5 BTC for 30,000 USD with a 30 USD fee, and the funds are already held. List every posting. Would you use signed amounts, or positive amounts marked debit or credit, and why?

**My answer**

> signed amonuts to visually show an increase or decrease unless this can be prone to bugs

**Improved answer**

Signed amounts are a reasonable choice: each asset in an entry must sum to zero, and a balance is a plain sum. The risk is direction. If every sign is flipped, the entry still balances but money moves the wrong way, and swapped debit and credit labels have the same weakness. Tests must check direction as well as balance.

*The list of postings is still to be answered.*

### 2. What does `new BigDecimal("1.0").equals(new BigDecimal("1.00"))` return, and where could that bite your ledger?

**My answer**

> false, When debits.equals(credit) returns false if its 10.50 c and 10.5 d

**Improved answer**

`false`. `equals` compares value and scale, so `10.50` and `10.5` differ. Compare with `compareTo(...) == 0`, or check a signed sum with `signum() == 0`. The generated `equals` of a record uses `BigDecimal.equals`, so two records holding the same amount at different scales are not equal.

### 3. A customer has 100 USD available. Two transactions each read the balance, see enough, and insert a hold of 80. What happens at Postgres's default isolation level, and how could you prevent it? Appending rows never overwrites anything, so why is that not enough?

**My answer**

> not sure

**Improved answer**

At `READ COMMITTED`, neither transaction sees the other's uncommitted hold. Both read 100, insert 80 and commit, leaving -60 available. They write different rows, so Postgres sees no conflict, although each decision depended on data the other changed. This is write skew.

*Prevention is still to be answered, at the holds step.*

## End of milestone

Not asked yet.
