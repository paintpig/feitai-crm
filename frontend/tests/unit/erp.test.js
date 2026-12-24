import { describe, expect, it } from 'vitest'
import { formatDateTime, inventoryActionLabel, passRateText } from '../../src/utils/erp'

describe('ERP display helpers', () => {
  it('formats inventory timestamps in the Shanghai timezone', () => {
    expect(formatDateTime('2026-12-19T09:53:53.450+00:00')).toBe('2026-12-19 17:53:53')
    expect(formatDateTime(null)).toBe('—')
  })

  it('localizes inventory business types', () => {
    expect(inventoryActionLabel({ bizType: 'SPARE_OPENING' })).toBe('备件期初')
    expect(inventoryActionLabel({ bizType: 'PURCHASE_IN' })).toBe('采购入库')
    expect(inventoryActionLabel({ bizType: 'UNKNOWN' })).toBe('库存变动')
  })

  it('does not show a zero pass rate when no batch has been concluded', () => {
    expect(passRateText(0, 0)).toBe('—')
    expect(passRateText(96.5, 200)).toBe('96.50%')
  })
})
