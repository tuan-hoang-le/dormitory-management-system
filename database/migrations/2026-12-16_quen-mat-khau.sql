ALTER TABLE approval_requests DROP CONSTRAINT ck_approval_action;
ALTER TABLE approval_requests ADD CONSTRAINT ck_approval_action CHECK (action_type IN ('CONTRACT_TERMINATE', 'CONTRACT_CANCEL', 'INVOICE_CANCEL', 'PASSWORD_RESET'));
