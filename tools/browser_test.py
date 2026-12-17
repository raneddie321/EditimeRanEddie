from playwright.sync_api import sync_playwright
with sync_playwright() as p:
 b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
 for w,h in [(1366,850),(390,844),(800,1000)]:
  page=b.new_page(viewport={'width':w,'height':h},reduced_motion="reduce")
  page.goto('http://127.0.0.1:8071')
  page.screenshot(path='/tmp/web%d.png'%w)
  assert page.evaluate("document.body.scrollWidth <= innerWidth")
  page.locator("#watch").click()
  page.wait_for_function("document.querySelector('video').currentTime > 0",timeout=6000)
  page.locator("#close").click()
  page.wait_for_function("document.querySelector('video').paused")
  page.locator('.swap').first.click()
  assert page.locator('.frames button').last.get_attribute('aria-pressed')=='true'
  page.locator('summary').first.click()
  assert page.locator('details').first.get_attribute('open')!=None
  print(w,'ok')
