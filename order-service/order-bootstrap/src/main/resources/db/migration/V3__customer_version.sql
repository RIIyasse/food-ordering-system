-- The version of each customer copy (PLAN-0003 task 4): an event changes the copy only if its version is newer, so a
-- late or repeated event never brings old values back. A deleted customer stays as a row with deleted = true: an
-- update arriving after the delete then finds a newer version and cannot create the customer again.
ALTER TABLE "order".customers ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE "order".customers ADD COLUMN deleted boolean NOT NULL DEFAULT false;
