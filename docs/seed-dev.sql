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