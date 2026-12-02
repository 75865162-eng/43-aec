-- t_sys_query_field 错字修复前备份 20261201_224752
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E9BB98E8AEA4E7AB9DE4BBB7') WHERE fquery='advadgroups' AND ffield='defaultBid';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E5BBBAE8AEAEE7AB9DE4BBB7') WHERE fquery='advadgroups' AND ffield='suggestBid';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E58AA8E68081E7AB9DE4BBB7') WHERE fquery='advcampaigns' AND ffield='bidding';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E585B3E994AEE8AF8DE7AB9DE4BBB7') WHERE fquery='advkeywords' AND ffield='bid';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E58CB9E9858DE7B1BBE59D8B') WHERE fquery='advkeywords' AND ffield='matchType';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E5BBBAE8AEAEE7AB9DE4BBB7') WHERE fquery='advkeywords1' AND ffield='suggestBid';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E58CB9E9858DE7B1BBE59D8B') WHERE fquery='advsearchtargets' AND ffield='targetingType';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E58CB9E9858DE7B1BBE59D8B') WHERE fquery='advsearchterms' AND ffield='matchType';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E59586E59381E68A95E694BEE7AB9DE4BBB7') WHERE fquery='advtargets' AND ffield='bid';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E58CB9E9858DE7B1BBE59D8B') WHERE fquery='advtargets' AND ffield='expressionType';
UPDATE db_admin.t_sys_query_field SET title=UNHEX('E5BBBAE8AEAEE7AB9DE4BBB7') WHERE fquery='advtargets1' AND ffield='suggestBid';
