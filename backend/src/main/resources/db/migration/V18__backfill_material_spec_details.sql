-- Backfill the specification inputs that produced the six canonical seed
-- material codes. Without these values, the edit dialog can load the category
-- form but every specification field appears blank.

UPDATE md_material
SET ext_json = JSON_SET(
        COALESCE(ext_json, JSON_OBJECT()),
        '$.material_rule_inputs',
        JSON_OBJECT(
            'voltage', '132.0',
            'supplierCode', 'HX',
            'foilModel', '100LH06',
            'widthMm', '6.5'
        )
    ),
    parse_json = JSON_SET(
        COALESCE(parse_json, JSON_OBJECT()),
        '$.rule_code', 'FOIL_ANODE',
        '$.rule_inputs', JSON_OBJECT(
            'voltage', '132.0',
            'supplierCode', 'HX',
            'foilModel', '100LH06',
            'widthMm', '6.5'
        )
    )
WHERE part_no = '1132.0HX100LH06065';

UPDATE md_material
SET ext_json = JSON_SET(
        COALESCE(ext_json, JSON_OBJECT()),
        '$.material_rule_inputs',
        JSON_OBJECT(
            'supplierCode', 'GY',
            'foilModel', '50CL04-2',
            'widthMm', '6.5'
        )
    ),
    parse_json = JSON_SET(
        COALESCE(parse_json, JSON_OBJECT()),
        '$.rule_code', 'FOIL_CATHODE',
        '$.rule_inputs', JSON_OBJECT(
            'supplierCode', 'GY',
            'foilModel', '50CL04-2',
            'widthMm', '6.5'
        )
    )
WHERE part_no = '2GY50CL04-2065';

UPDATE md_material
SET ext_json = JSON_SET(
        COALESCE(ext_json, JSON_OBJECT()),
        '$.material_rule_inputs',
        JSON_OBJECT('electrolyteModel', 'CP-01')
    ),
    parse_json = JSON_SET(
        COALESCE(parse_json, JSON_OBJECT()),
        '$.rule_code', 'ELECTROLYTE',
        '$.rule_inputs', JSON_OBJECT('electrolyteModel', 'CP-01')
    )
WHERE part_no = '5CP-01';

UPDATE md_material
SET ext_json = JSON_SET(
        COALESCE(ext_json, JSON_OBJECT()),
        '$.material_rule_inputs',
        JSON_OBJECT(
            'diameterMm', '8.0',
            'heightMm', '11.8',
            'burstCode', 'A',
            'neckCode', 'N'
        )
    ),
    parse_json = JSON_SET(
        COALESCE(parse_json, JSON_OBJECT()),
        '$.rule_code', 'CASE',
        '$.rule_inputs', JSON_OBJECT(
            'diameterMm', '8.0',
            'heightMm', '11.8',
            'burstCode', 'A',
            'neckCode', 'N'
        )
    )
WHERE part_no = '6080118AN';

UPDATE md_material
SET ext_json = JSON_SET(
        COALESCE(ext_json, JSON_OBJECT()),
        '$.material_rule_inputs',
        JSON_OBJECT(
            'rubberMaterial', 'R',
            'rubberAppearance', 'P',
            'diameterMm', '7.3',
            'thicknessMm', '2.6',
            'holeDiameterMm', '1.1'
        )
    ),
    parse_json = JSON_SET(
        COALESCE(parse_json, JSON_OBJECT()),
        '$.rule_code', 'RUBBER',
        '$.rule_inputs', JSON_OBJECT(
            'rubberMaterial', 'R',
            'rubberAppearance', 'P',
            'diameterMm', '7.3',
            'thicknessMm', '2.6',
            'holeDiameterMm', '1.1'
        )
    )
WHERE part_no = '7RP0732611';

UPDATE md_material
SET ext_json = JSON_SET(
        COALESCE(ext_json, JSON_OBJECT()),
        '$.material_rule_inputs',
        JSON_OBJECT(
            'leadType', 'R',
            'seriesCode', 'HS',
            'capacitanceCode', '121',
            'toleranceCode', 'M',
            'voltageCode', '2G',
            'diameterCode', '18',
            'heightCode', '30',
            'sealCode', '3',
            'sleeveCode', 'V',
            'brandCode', '1',
            'specialCode', 'AZ',
            'formingCode', 'CZ',
            'formingSizeCode', '30'
        )
    ),
    parse_json = JSON_SET(
        COALESCE(parse_json, JSON_OBJECT()),
        '$.rule_code', 'PRODUCT',
        '$.rule_inputs', JSON_OBJECT(
            'leadType', 'R',
            'seriesCode', 'HS',
            'capacitanceCode', '121',
            'toleranceCode', 'M',
            'voltageCode', '2G',
            'diameterCode', '18',
            'heightCode', '30',
            'sealCode', '3',
            'sleeveCode', 'V',
            'brandCode', '1',
            'specialCode', 'AZ',
            'formingCode', 'CZ',
            'formingSizeCode', '30'
        )
    )
WHERE part_no = 'RHS121M2G18303V1AZCZ30';

UPDATE md_material
SET ext_json = JSON_SET(
        COALESCE(ext_json, JSON_OBJECT()),
        '$.material_rule_code', 'GENERIC',
        '$.material_rule_version', 'NTFT-A00-2026.8.6',
        '$.material_rule_inputs',
        JSON_OBJECT('genericIdentifier', REPLACE(UPPER(part_no), '-', ''))
    ),
    parse_json = JSON_SET(
        COALESCE(parse_json, JSON_OBJECT()),
        '$.rule_code', 'GENERIC',
        '$.rule_inputs',
        JSON_OBJECT('genericIdentifier', REPLACE(UPPER(part_no), '-', ''))
    )
WHERE part_no LIKE 'SP-%';
