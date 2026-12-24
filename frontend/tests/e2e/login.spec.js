import { expect, test } from '@playwright/test'

test('login page is available without credentials', async ({ page }) => {
  await page.goto('/login')

  await expect(page.getByRole('heading', { name: '飞泰管理平台' })).toBeVisible()
  await expect(page.getByLabel('用户名')).toBeVisible()
  await expect(page.getByLabel('密码')).toBeVisible()
  await expect(page.getByRole('button', { name: '进入飞泰管理平台' })).toBeVisible()
})
