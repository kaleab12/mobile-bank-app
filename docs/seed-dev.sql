-- DEVELOPMENT SEED DATA (fake customers only, never real data)
-- Run in the "mobilebank" database AFTER the app has started once,
-- because Hibernate creates the tables on first start.

INSERT INTO main_bank (account_number, username, email, phone_number, balance, version) VALUES
                                                                                            ('2400000001', 'abel',   'abel@example.com',   '0911000001', 5000.00, 0),
                                                                                            ('2400000002', 'kebede', 'kebede@example.com', '0911000002', 1500.00, 0),
                                                                                            ('2400000003', 'sara',   'sara@example.com',   '0911000003',   40.00, 0);

-- abel   : plenty of money, for normal tests
-- kebede : a second customer, to test ownership
-- sara   : balance under 50 birr, to test the minimum balance rule

-- RESET (only when you want to start from zero; order matters)
-- DROP TABLE IF EXISTS mobile_bank;
-- DROP TABLE IF EXISTS main_bank;
-- Dev other banks. Development only. Run after the app has started once.
INSERT INTO dev_banks (code, name) VALUES
                                        ('ABY', 'Abyssinia Bank'),
                                        ('AWB', 'Awash Bank'),
                                        ('DSH', 'Dashen Bank');

INSERT INTO dev_bank_accounts (bank_code, account_number, holder_name, balance, behavior) VALUES
                                                                                               ('ABY', '1000111122', 'Hana Mekonnen',     2500.00, 'NORMAL'),
                                                                                               ('AWB', '2000222233', 'Dawit Bekele',      8000.00, 'NORMAL'),
                                                                                               ('DSH', '3000333344', 'Meron Tadesse',      300.00, 'NORMAL'),
                                                                                               ('ABY', '1000999900', 'Test Failing',         0.00, 'FAIL'),
                                                                                               ('AWB', '2000999900', 'Test Timeout',         0.00, 'TIMEOUT'),
                                                                                               ('DSH', '3000999901', 'Test Timeout Fail',    0.00, 'TIMEOUT_FAIL');

-- NORMAL      : succeeds at once
-- FAIL        : refused at once, to test the reversal
-- TIMEOUT     : no answer, later turns out SUCCESS (PENDING then SUCCESS)
-- TIMEOUT_FAIL: no answer, later turns out FAILED (PENDING then REVERSED)