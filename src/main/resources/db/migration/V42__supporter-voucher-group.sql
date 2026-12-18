-- identifies the group a voucher belongs to: the prefix of its code and the supporter type it was created for
-- (same values as in the voucher template)
alter table supporter_voucher
    add column code_prefix varchar(255);
alter table supporter_voucher
    add column type varchar(255);

-- existing codes have the format <prefix>-<random suffix without dash>
update supporter_voucher
set code_prefix = regexp_replace(supporter_voucher.code, '-[^-]*$', ''),
    type        = supporter.type
from supporter
where supporter.id = supporter_voucher.fk_supporter;

alter table supporter_voucher
    alter column code_prefix set not null;
alter table supporter_voucher
    alter column type set not null;
