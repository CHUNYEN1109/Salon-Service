import { expect, test } from '@playwright/test'

test('home page loads and reaches the backend', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('heading', { name: /client hairstyle history/i })).toBeVisible()
  await expect(page.getByRole('status')).toHaveText('Backend: ok')
})
