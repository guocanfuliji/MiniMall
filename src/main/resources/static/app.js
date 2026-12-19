/* MiniMall 前端单页应用（原生 JS，无构建步骤） */
(function () {
  'use strict';

  // ==================== 全局状态 ====================
  const state = {
    token: localStorage.getItem('mm_token') || '',
    user: null,
    categories: [],
    cartCount: 0,
    home: null,
    ordersQuery: { status: '', page: 1 },
    adminProductQuery: { keyword: '', status: '', page: 1 },
    addresses: [],
    pendingBuy: null,
  };
  try {
    state.user = JSON.parse(localStorage.getItem('mm_user') || 'null');
  } catch (e) {
    state.user = null;
  }
  if (!state.token) state.user = null;

  const ORDER_STATUS_TABS = [
    ['', '全部'],
    ['PENDING_PAYMENT', '待支付'],
    ['PAID', '待发货'],
    ['SHIPPED', '待收货'],
    ['COMPLETED', '已完成'],
    ['CANCELLED', '已取消'],
  ];

  // ==================== 基础工具 ====================
  function escapeHtml(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }

  function money(value) {
    return '¥' + Number(value || 0).toFixed(2);
  }

  function fmtTime(iso) {
    return iso ? String(iso).replace('T', ' ').slice(0, 16) : '';
  }

  function toast(message, type) {
    const root = document.getElementById('toastRoot');
    while (root.children.length >= 3) root.firstElementChild.remove();
    const el = document.createElement('div');
    el.className = 'toast ' + (type || 'ok');
    el.textContent = message;
    root.appendChild(el);
    setTimeout(function () {
      el.classList.add('out');
      setTimeout(function () { el.remove(); }, 250);
    }, 2300);
  }

  function showModal(html) {
    document.getElementById('modalRoot').innerHTML =
      '<div class="modal-overlay" onclick="A.overlayClick(event)"><div class="modal" onclick="event.stopPropagation()">' +
      html + '</div></div>';
    document.body.classList.add('modal-open');
  }

  function closeModal() {
    document.getElementById('modalRoot').innerHTML = '';
    document.body.classList.remove('modal-open');
  }

  function overlayClick(event) {
    if (event.target.classList.contains('modal-overlay')) closeModal();
  }

  function go(path) {
    const target = '#/' + path;
    if (location.hash === target) render();
    else location.hash = target;
  }

  function parseRoute() {
    const raw = location.hash.replace(/^#\/?/, '');
    const pieces = raw.split('?');
    const parts = (pieces[0] || 'home').split('/');
    return {
      name: parts[0] || 'home',
      param: parts[1] || '',
      query: new URLSearchParams(pieces[1] || ''),
    };
  }

  // ==================== API 封装 ====================
  async function api(path, options) {
    const opts = options || {};
    const headers = { 'Content-Type': 'application/json' };
    if (state.token) headers.Authorization = 'Bearer ' + state.token;
    let res;
    try {
      res = await fetch(path, {
        method: opts.method || 'GET',
        headers: headers,
        body: opts.body != null ? JSON.stringify(opts.body) : undefined,
      });
    } catch (e) {
      const err = new Error('网络异常，请确认服务已启动');
      err.status = 0;
      throw err;
    }
    let payload = null;
    try { payload = await res.json(); } catch (e) { payload = null; }
    if (!res.ok || !payload || payload.code !== 0) {
      if (res.status === 401 && state.token && !path.startsWith('/api/auth/')) {
        clearAuth();
        updateHeader();
      }
      const err = new Error((payload && payload.message) || ('请求失败（HTTP ' + res.status + '）'));
      err.status = res.status;
      err.code = payload ? payload.code : null;
      throw err;
    }
    return payload.data;
  }

  // ==================== 登录态 ====================
  function saveAuth(token, user) {
    state.token = token;
    state.user = user;
    localStorage.setItem('mm_token', token);
    localStorage.setItem('mm_user', JSON.stringify(user));
  }

  function clearAuth() {
    state.token = '';
    state.user = null;
    state.cartCount = 0;
    localStorage.removeItem('mm_token');
    localStorage.removeItem('mm_user');
    updateCartBadge();
  }

  function requireLogin() {
    if (!state.token) {
      openAuth('login');
      return false;
    }
    return true;
  }

  function updateCartBadge() {
    const badge = document.getElementById('cartBadge');
    if (!badge) return;
    badge.hidden = state.cartCount <= 0;
    badge.textContent = state.cartCount > 99 ? '99+' : String(state.cartCount);
  }

  function updateHeader() {
    const area = document.getElementById('userArea');
    if (state.token && state.user) {
      area.innerHTML =
        '<span class="hello">Hi，' + escapeHtml(state.user.nickname) + '</span>' +
        '<a class="btn btn-ghost btn-sm" href="#/address">地址</a>' +
        (state.user.role === 'ADMIN' ? '<a class="btn btn-ghost btn-sm" href="#/admin">管理后台</a>' : '') +
        '<button class="btn btn-ghost btn-sm" onclick="A.logout()">退出</button>';
    } else {
      area.innerHTML =
        '<button class="btn btn-ghost btn-sm" onclick="A.openAuth(\'login\')">登录</button>' +
        '<button class="btn btn-primary btn-sm" onclick="A.openAuth(\'register\')">注册</button>';
    }
  }

  async function refreshCart() {
    if (!state.token) {
      state.cartCount = 0;
      updateCartBadge();
      return null;
    }
    const cart = await api('/api/cart');
    state.cartCount = cart.totalQuantity;
    updateCartBadge();
    return cart;
  }

  function setActiveNav(name) {
    document.querySelectorAll('#mainNav a').forEach(function (a) {
      a.classList.toggle('active', a.dataset.nav === name);
    });
  }

  // ==================== 通用片段 ====================
  function imageTileHtml(imageUrl, alt, hue, cls) {
    const h = 'style="--hue:' + hue + '"';
    if (imageUrl && /^https?:\/\//i.test(imageUrl)) {
      return '<div class="thumb ' + (cls || '') + '" ' + h + '><img src="' + escapeHtml(imageUrl) +
        '" alt="' + escapeHtml(alt) + '" loading="lazy"></div>';
    }
    return '<div class="thumb ' + (cls || '') + '" ' + h + '><span class="thumb-emoji">' +
      escapeHtml(imageUrl || '🛍️') + '</span></div>';
  }

  function emptyStateHtml(title, sub) {
    return '<div class="card empty"><div class="empty-emoji">🛍️</div><h3>' + escapeHtml(title) + '</h3>' +
      (sub ? '<p class="muted">' + escapeHtml(sub) + '</p>' : '') + '</div>';
  }

  function loginPromptHtml(action) {
    return '<div class="card empty"><div class="empty-emoji">🔐</div><h3>登录后' + escapeHtml(action) + '</h3>' +
      '<p class="muted">登录或注册后即可继续</p><div class="center">' +
      '<button class="btn btn-primary" onclick="A.openAuth(\'login\')">去登录</button></div></div>';
  }

  function paginationHtml(page, totalPages, fnName) {
    if (totalPages <= 1) return '';
    const pages = [];
    for (let i = 1; i <= totalPages; i++) {
      if (i === 1 || i === totalPages || Math.abs(i - page) <= 1) pages.push(i);
      else if (pages[pages.length - 1] !== '...') pages.push('...');
    }
    let html = '<nav class="pagination">';
    html += '<button class="page-btn"' + (page <= 1 ? ' disabled' : '') + ' onclick="A.' + fnName + '(' + (page - 1) + ')">上一页</button>';
    pages.forEach(function (p) {
      if (p === '...') html += '<span class="page-gap">…</span>';
      else html += '<button class="page-btn' + (p === page ? ' active' : '') + '" onclick="A.' + fnName + '(' + p + ')">' + p + '</button>';
    });
    html += '<button class="page-btn"' + (page >= totalPages ? ' disabled' : '') + ' onclick="A.' + fnName + '(' + (page + 1) + ')">下一页</button>';
    return html + '</nav>';
  }

  // ==================== 首页 ====================
  function homeUrl(patch) {
    const q = Object.assign({ keyword: '', categoryId: '', sort: 'latest', page: 1 }, state.home || {}, patch || {});
    const params = new URLSearchParams();
    if (q.keyword) params.set('keyword', q.keyword);
    if (q.categoryId) params.set('categoryId', q.categoryId);
    if (q.sort && q.sort !== 'latest') params.set('sort', q.sort);
    if (q.page && q.page > 1) params.set('page', q.page);
    const qs = params.toString();
    return 'home' + (qs ? '?' + qs : '');
  }

  async function renderHome(app, query) {
    const keyword = query.get('keyword') || '';
    const categoryId = query.get('categoryId') || '';
    const sort = query.get('sort') || 'latest';
    const page = Math.max(1, parseInt(query.get('page') || '1', 10) || 1);
    state.home = { keyword: keyword, categoryId: categoryId, sort: sort, page: page };
    document.getElementById('searchInput').value = keyword;

    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', '12');
    params.set('sort', sort);
    if (keyword) params.set('keyword', keyword);
    if (categoryId) params.set('categoryId', categoryId);
    const data = await api('/api/products?' + params.toString());

    const sortOptions = [['latest', '默认排序'], ['sales_desc', '销量优先'], ['price_asc', '价格从低到高'], ['price_desc', '价格从高到低']];
    app.innerHTML =
      '<section class="hero"><div>' +
      '<p class="hero-kicker">MINIMALL · 精选好物</p>' +
      '<h1>把喜欢的东西，装进购物车</h1>' +
      '<p class="hero-sub">数码、家居、服饰、零食与好书，一站式购齐。注册即可下单体验完整购物流程。</p>' +
      '</div><div class="hero-art">🛒</div></section>' +
      '<section class="filters">' +
      '<div class="chips">' +
      '<button class="chip' + (categoryId === '' ? ' active' : '') + '" onclick="A.setCategory(\'\')">全部</button>' +
      state.categories.map(function (c) {
        return '<button class="chip' + (String(c.id) === categoryId ? ' active' : '') + '" onclick="A.setCategory(\'' + c.id + '\')">' + escapeHtml(c.name) + '</button>';
      }).join('') +
      '</div>' +
      '<div class="toolbar-right">' +
      (keyword ? '<span class="kw-tag">搜索：' + escapeHtml(keyword) + ' <a href="javascript:void(0)" onclick="A.setKeyword(\'\')">✕</a></span>' : '') +
      '<span class="muted">共 ' + data.total + ' 件商品</span>' +
      '<select class="select" onchange="A.setSort(this.value)">' +
      sortOptions.map(function (o) {
        return '<option value="' + o[0] + '"' + (sort === o[0] ? ' selected' : '') + '>' + o[1] + '</option>';
      }).join('') +
      '</select></div></section>' +
      (data.items.length
        ? '<section class="grid">' + data.items.map(productCardHtml).join('') + '</section>'
        : emptyStateHtml('没有找到相关商品', '换个关键词或分类试试')) +
      paginationHtml(data.page, data.totalPages, 'goHomePage');
  }

  function productCardHtml(p) {
    const hue = (p.id * 47) % 360;
    const soldOut = p.stock <= 0;
    const stockClass = soldOut ? 'out' : (p.stock <= 10 ? 'low' : '');
    const stockText = soldOut ? '已售罄' : (p.stock <= 10 ? '仅剩 ' + p.stock + ' 件' : '库存 ' + p.stock);
    return '<article class="card product-card">' +
      '<a class="thumb-link" href="#/product/' + p.id + '">' + imageTileHtml(p.imageUrl, p.name, hue, '') + '</a>' +
      '<div class="product-body">' +
      '<a class="product-name" href="#/product/' + p.id + '">' + escapeHtml(p.name) + '</a>' +
      '<p class="product-sub">' + escapeHtml(p.subtitle || '') + '</p>' +
      '<div class="product-meta"><span class="price">' + money(p.price) + '</span><span class="muted small">已售 ' + p.sales + '</span></div>' +
      '<div class="product-foot"><span class="stock ' + stockClass + '">' + stockText + '</span>' +
      '<button class="btn btn-primary btn-sm"' + (soldOut ? ' disabled' : '') + ' onclick="A.addToCart(' + p.id + ', 1, this)">加入购物车</button></div>' +
      '</div></article>';
  }

  async function addToCart(productId, quantity, btn) {
    if (!requireLogin()) return;
    if (btn) btn.disabled = true;
    try {
      const cart = await api('/api/cart/items', { method: 'POST', body: { productId: productId, quantity: quantity } });
      state.cartCount = cart.totalQuantity;
      updateCartBadge();
      toast('已加入购物车');
    } catch (e) {
      toast(e.message, 'error');
    } finally {
      if (btn) btn.disabled = false;
    }
  }

  // ==================== 商品详情 ====================
  async function renderProduct(app, id) {
    const p = await api('/api/products/' + encodeURIComponent(id));
    const hue = (p.id * 47) % 360;
    const soldOut = p.stock <= 0;
    const maxQty = Math.max(1, Math.min(99, p.stock));
    app.innerHTML =
      '<a class="back-link" href="#/home">← 继续逛逛</a>' +
      '<section class="card detail">' +
      imageTileHtml(p.imageUrl, p.name, hue, 'detail-thumb') +
      '<div class="detail-info">' +
      '<span class="cat-tag">' + escapeHtml(p.categoryName || '未分类') + '</span>' +
      '<h1>' + escapeHtml(p.name) + '</h1>' +
      '<p class="detail-sub">' + escapeHtml(p.subtitle || '') + '</p>' +
      '<div class="detail-price-row"><span class="price price-lg">' + money(p.price) + '</span>' +
      '<span class="muted">已售 ' + p.sales + ' 件 · 库存 ' + p.stock + ' 件</span></div>' +
      '<div class="qty-row"><span class="muted">购买数量</span>' +
      '<div class="stepper">' +
      '<button type="button" onclick="A.stepQty(-1)">−</button>' +
      '<input id="detailQty" type="number" min="1" max="' + maxQty + '" value="1">' +
      '<button type="button" onclick="A.stepQty(1)">＋</button>' +
      '</div>' + (soldOut ? '<span class="tag tag-danger">已售罄</span>' : '') + '</div>' +
      '<div class="detail-actions">' +
      '<button class="btn btn-primary btn-lg"' + (soldOut ? ' disabled' : '') + ' onclick="A.detailAddToCart(' + p.id + ', this)">加入购物车</button>' +
      '<button class="btn btn-dark btn-lg"' + (soldOut ? ' disabled' : '') + ' onclick="A.buyNow(' + p.id + ')">立即购买</button>' +
      '</div>' +
      '<div class="detail-desc"><h3>商品详情</h3><p>' + escapeHtml(p.description || '暂无描述') + '</p></div>' +
      '</div></section>';
  }

  function stepQty(delta) {
    const input = document.getElementById('detailQty');
    if (!input) return;
    const max = parseInt(input.max, 10) || 99;
    let value = (parseInt(input.value, 10) || 1) + delta;
    value = Math.max(1, Math.min(max, value));
    input.value = value;
  }

  async function detailAddToCart(productId, btn) {
    if (!requireLogin()) return;
    const input = document.getElementById('detailQty');
    const qty = Math.max(1, parseInt((input && input.value) || '1', 10) || 1);
    await addToCart(productId, qty, btn);
  }

  async function buyNow(productId) {
    if (!requireLogin()) return;
    const input = document.getElementById('detailQty');
    const quantity = Math.max(1, parseInt((input && input.value) || '1', 10) || 1);
    try {
      const p = await api('/api/products/' + productId);
      await openCheckout('buy', {
        items: [{ productId: productId, quantity: quantity }],
        lines: [{ name: p.name, price: p.price, quantity: quantity }],
      });
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  // ==================== 购物车 ====================
  async function renderCart(app) {
    if (!requireLogin()) {
      app.innerHTML = loginPromptHtml('查看购物车');
      return;
    }
    const cart = await refreshCart();
    if (!cart.items.length) {
      app.innerHTML = '<div class="page-head"><h2 class="page-title">购物车</h2></div>' +
        emptyStateHtml('购物车还是空的', '去挑几件喜欢的商品吧') +
        '<div class="center"><a class="btn btn-primary" href="#/home">去逛逛</a></div>';
      return;
    }
    app.innerHTML =
      '<div class="page-head"><h2 class="page-title">购物车 <span class="muted">（' + cart.itemCount + ' 种商品）</span></h2>' +
      '<button class="btn btn-ghost btn-sm" onclick="A.clearCart()">清空购物车</button></div>' +
      '<section class="card cart-list">' + cart.items.map(cartItemHtml).join('') + '</section>' +
      '<div class="card cart-summary">' +
      '<div>共 <b>' + cart.totalQuantity + '</b> 件商品，合计：<span class="price price-lg">' + money(cart.totalAmount) + '</span></div>' +
      '<button class="btn btn-primary btn-lg" onclick="A.checkoutCart()">去结算</button></div>';
  }

  function cartItemHtml(item) {
    const hue = (item.productId * 47) % 360;
    const maxQty = Math.min(99, Math.max(item.quantity, item.stock));
    return '<div class="cart-item' + (item.onSale ? '' : ' disabled') + '">' +
      '<a href="#/product/' + item.productId + '">' + imageTileHtml(item.imageUrl, item.name, hue, 'cart-thumb') + '</a>' +
      '<div class="cart-info">' +
      '<a class="product-name" href="#/product/' + item.productId + '">' + escapeHtml(item.name) + '</a>' +
      (item.onSale ? '' : '<span class="tag tag-danger">已下架</span>') +
      '<div class="muted small">单价 ' + money(item.price) + ' · 库存 ' + item.stock + '</div>' +
      '</div>' +
      '<div class="stepper">' +
      '<button type="button"' + ((!item.onSale || item.quantity <= 1) ? ' disabled' : '') + ' onclick="A.cartQty(' + item.id + ', ' + (item.quantity - 1) + ')">−</button>' +
      '<span class="stepper-val">' + item.quantity + '</span>' +
      '<button type="button"' + ((!item.onSale || item.quantity >= maxQty) ? ' disabled' : '') + ' onclick="A.cartQty(' + item.id + ', ' + (item.quantity + 1) + ')">＋</button>' +
      '</div>' +
      '<div class="cart-subtotal price">' + money(item.subtotal) + '</div>' +
      '<button class="icon-btn" title="删除" onclick="A.removeCartItem(' + item.id + ')">✕</button>' +
      '</div>';
  }

  async function cartQty(itemId, quantity) {
    if (quantity < 1) return;
    try {
      await api('/api/cart/items/' + itemId, { method: 'PUT', body: { quantity: quantity } });
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function removeCartItem(itemId) {
    try {
      await api('/api/cart/items/' + itemId, { method: 'DELETE' });
      toast('已从购物车移除');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function clearCart() {
    if (!confirm('确定清空购物车吗？')) return;
    try {
      await api('/api/cart', { method: 'DELETE' });
      toast('购物车已清空');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function checkoutCart() {
    try {
      const cart = await refreshCart();
      if (!cart || !cart.items.length) {
        toast('购物车是空的', 'error');
        render();
        return;
      }
      const sellable = cart.items.filter(function (i) { return i.onSale; });
      if (!sellable.length) {
        toast('购物车中没有在售商品，请先移除已下架商品', 'error');
        return;
      }
      await openCheckout('cart', {
        lines: sellable.map(function (i) { return { name: i.name, price: i.price, quantity: i.quantity }; }),
      });
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  // ==================== 结算弹窗 ====================
  async function openCheckout(mode, payload) {
    state.pendingBuy = mode === 'buy' ? payload : null;
    let addresses = [];
    try { addresses = await api('/api/addresses'); } catch (e) { addresses = []; }
    const lines = payload.lines || [];
    const total = lines.reduce(function (sum, l) { return sum + Number(l.price) * l.quantity; }, 0);
    const defaultAddress = addresses.find(function (a) { return a.defaulted; }) || addresses[0] || null;
    const linesHtml = lines.map(function (l) {
      return '<div class="co-line"><span>' + escapeHtml(l.name) + ' × ' + l.quantity + '</span><span>' +
        money(Number(l.price) * l.quantity) + '</span></div>';
    }).join('');
    let addressesHtml = '';
    if (addresses.length) {
      addressesHtml = addresses.map(function (a) {
        return '<label class="addr-option">' +
          '<input type="radio" name="coAddress" value="' + a.id + '"' + (defaultAddress && a.id === defaultAddress.id ? ' checked' : '') + '>' +
          '<div><b>' + escapeHtml(a.receiver) + '</b> <span class="muted">' + escapeHtml(a.phone) + '</span>' +
          (a.defaulted ? '<span class="tag tag-brand">默认</span>' : '') +
          '<div class="muted small">' + escapeHtml(a.detail) + '</div></div></label>';
      }).join('') +
        '<label class="addr-option"><input type="radio" name="coAddress" value="new"><div><b>使用新地址</b></div></label>';
    }
    showModal(
      '<div class="modal-head"><h3>确认订单</h3><button class="icon-btn" onclick="A.closeModal()">✕</button></div>' +
      '<div class="modal-body">' +
      '<div class="co-section"><h4>商品清单</h4>' + linesHtml +
      '<div class="co-total">合计 <span class="price">' + money(total) + '</span></div></div>' +
      '<div class="co-section"><h4>收货信息</h4>' +
      '<div id="coAddressList">' + addressesHtml + '</div>' +
      '<div id="coNewAddress" class="form-grid"' + (addresses.length ? ' hidden' : '') + '>' +
      '<input id="coReceiver" class="input" maxlength="50" placeholder="收货人姓名" value="' + escapeHtml((state.user && state.user.nickname) || '') + '">' +
      '<input id="coPhone" class="input" maxlength="11" placeholder="手机号（11 位）">' +
      '<input id="coDetail" class="input span-2" maxlength="200" placeholder="详细地址：省市区 + 街道门牌号">' +
      '</div></div>' +
      '<div class="co-section"><h4>订单备注</h4><input id="coRemark" class="input" maxlength="200" placeholder="选填，如：尽快发货"></div>' +
      '</div>' +
      '<div class="modal-foot">' +
      '<button class="btn btn-ghost" onclick="A.closeModal()">再想想</button>' +
      '<button class="btn btn-primary btn-lg" id="coSubmit" onclick="A.submitOrder(\'' + mode + '\')">提交订单 · ' + money(total) + '</button>' +
      '</div>'
    );
    document.querySelectorAll('input[name="coAddress"]').forEach(function (radio) {
      radio.addEventListener('change', function () {
        const checked = document.querySelector('input[name="coAddress"]:checked');
        const showNew = !checked || checked.value === 'new';
        document.getElementById('coNewAddress').hidden = !showNew;
      });
    });
  }

  async function submitOrder(mode) {
    const payload = {};
    const checked = document.querySelector('input[name="coAddress"]:checked');
    if (!checked || checked.value === 'new') {
      const receiver = document.getElementById('coReceiver').value.trim();
      const phone = document.getElementById('coPhone').value.trim();
      const detail = document.getElementById('coDetail').value.trim();
      if (!receiver || !phone || !detail) {
        toast('请填写完整的收货人、手机号和收货地址', 'error');
        return;
      }
      if (!/^1[3-9]\d{9}$/.test(phone)) {
        toast('手机号格式不正确', 'error');
        return;
      }
      payload.receiver = receiver;
      payload.phone = phone;
      payload.address = detail;
    } else {
      payload.addressId = Number(checked.value);
    }
    const remark = document.getElementById('coRemark').value.trim();
    if (remark) payload.remark = remark;
    if (mode === 'buy') payload.items = state.pendingBuy ? state.pendingBuy.items : [];

    const btn = document.getElementById('coSubmit');
    if (btn) btn.disabled = true;
    try {
      await api(mode === 'cart' ? '/api/orders/from-cart' : '/api/orders', { method: 'POST', body: payload });
      closeModal();
      toast('下单成功，请尽快完成支付');
      state.pendingBuy = null;
      try { await refreshCart(); } catch (e) { /* 忽略 */ }
      go('orders');
    } catch (e) {
      toast(e.message, 'error');
      if (btn) btn.disabled = false;
    }
  }

  // ==================== 我的订单 ====================
  function orderCardHtml(order, admin) {
    const items = order.items.map(function (it) {
      const hue = (it.productId * 47) % 360;
      return '<div class="order-item">' + imageTileHtml(it.productImage, it.productName, hue, 'order-thumb') +
        '<div class="order-item-info"><div class="product-name">' + escapeHtml(it.productName) + '</div>' +
        '<div class="muted small">' + money(it.productPrice) + ' × ' + it.quantity + '</div></div>' +
        '<div class="order-item-sub">' + money(it.subtotal) + '</div></div>';
    }).join('');
    const actions = admin ? adminOrderActions(order) : userOrderActions(order);
    return '<article class="card order-card">' +
      '<div class="order-head"><div><span class="muted">订单号</span> <b>' + escapeHtml(order.orderNo) + '</b>' +
      (admin ? ' <span class="tag">用户 #' + order.userId + '</span>' : '') + '</div>' +
      '<span class="status-pill status-' + order.status + '">' + escapeHtml(order.statusLabel) + '</span></div>' +
      '<div class="order-items">' + items + '</div>' +
      '<div class="order-meta">' +
      '<div class="muted">收货人：' + escapeHtml(order.receiver) + ' ' + escapeHtml(order.phone) + ' · ' + escapeHtml(order.address) +
      (order.remark ? ' · 备注：' + escapeHtml(order.remark) : '') + '</div>' +
      '<div class="muted">下单时间：' + fmtTime(order.createdAt) +
      (order.paidAt ? ' · 支付时间：' + fmtTime(order.paidAt) : '') +
      (order.shippedAt ? ' · 发货时间：' + fmtTime(order.shippedAt) : '') +
      (order.completedAt ? ' · 完成时间：' + fmtTime(order.completedAt) : '') +
      (order.cancelledAt ? ' · 取消时间：' + fmtTime(order.cancelledAt) : '') + '</div>' +
      '</div>' +
      '<div class="order-foot"><div>共 ' + order.totalQuantity + ' 件，合计 <span class="price">' + money(order.totalAmount) + '</span></div>' +
      '<div class="order-actions">' + actions + '</div></div>' +
      '</article>';
  }

  function userOrderActions(o) {
    if (o.status === 'PENDING_PAYMENT') {
      return '<button class="btn btn-ghost btn-sm" onclick="A.cancelOrder(' + o.id + ')">取消订单</button>' +
        '<button class="btn btn-primary btn-sm" onclick="A.payOrder(' + o.id + ')">立即支付</button>';
    }
    if (o.status === 'SHIPPED') {
      return '<button class="btn btn-primary btn-sm" onclick="A.confirmOrder(' + o.id + ')">确认收货</button>';
    }
    return '';
  }

  function adminOrderActions(o) {
    if (o.status === 'PAID') {
      return '<button class="btn btn-primary btn-sm" onclick="A.shipOrder(' + o.id + ')">发货</button>';
    }
    return '';
  }

  async function renderOrders(app, query) {
    if (!requireLogin()) {
      app.innerHTML = loginPromptHtml('查看订单');
      return;
    }
    const status = query.get('status') || '';
    const page = Math.max(1, parseInt(query.get('page') || '1', 10) || 1);
    state.ordersQuery = { status: status, page: page };
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', '5');
    if (status) params.set('status', status);
    const data = await api('/api/orders?' + params.toString());
    app.innerHTML =
      '<div class="page-head"><h2 class="page-title">我的订单</h2></div>' +
      '<div class="tabs">' + ORDER_STATUS_TABS.map(function (t) {
        return '<a class="tab' + (t[0] === status ? ' active' : '') + '" href="#/orders' + (t[0] ? '?status=' + t[0] : '') + '">' + t[1] + '</a>';
      }).join('') + '</div>' +
      (data.items.length ? data.items.map(function (o) { return orderCardHtml(o, false); }).join('')
        : emptyStateHtml('暂无相关订单', '下单后可以在这里查看订单进度')) +
      paginationHtml(data.page, data.totalPages, 'ordersPage');
  }

  async function payOrder(orderId) {
    try {
      await api('/api/orders/' + orderId + '/pay', { method: 'POST' });
      toast('支付成功');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function cancelOrder(orderId) {
    if (!confirm('确定取消该订单吗？取消后库存会立即归还。')) return;
    try {
      await api('/api/orders/' + orderId + '/cancel', { method: 'POST' });
      toast('订单已取消');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function confirmOrder(orderId) {
    if (!confirm('确认已经收到商品了吗？')) return;
    try {
      await api('/api/orders/' + orderId + '/confirm', { method: 'POST' });
      toast('确认收货成功');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  // ==================== 收货地址 ====================
  async function renderAddress(app) {
    if (!requireLogin()) {
      app.innerHTML = loginPromptHtml('管理收货地址');
      return;
    }
    const list = await api('/api/addresses');
    state.addresses = list;
    app.innerHTML =
      '<div class="page-head"><h2 class="page-title">收货地址</h2>' +
      '<button class="btn btn-primary" onclick="A.openAddressModal()">＋ 新增地址</button></div>' +
      (list.length
        ? '<div class="address-grid">' + list.map(function (a) {
          return '<div class="card address-card' + (a.defaulted ? ' is-default' : '') + '">' +
            '<div class="address-top"><b>' + escapeHtml(a.receiver) + '</b><span class="muted">' + escapeHtml(a.phone) + '</span>' +
            (a.defaulted ? '<span class="tag tag-brand">默认地址</span>' : '') + '</div>' +
            '<p class="address-detail">' + escapeHtml(a.detail) + '</p>' +
            '<div class="address-actions">' +
            (a.defaulted ? '' : '<button class="btn btn-ghost btn-sm" onclick="A.setDefaultAddress(' + a.id + ')">设为默认</button>') +
            '<button class="btn btn-ghost btn-sm" onclick="A.openAddressModal(' + a.id + ')">编辑</button>' +
            '<button class="btn btn-ghost btn-sm danger" onclick="A.deleteAddress(' + a.id + ')">删除</button>' +
            '</div></div>';
        }).join('') + '</div>'
        : emptyStateHtml('还没有收货地址', '添加一个地址，下单时可以直接选用'));
  }

  function openAddressModal(id) {
    const a = id ? state.addresses.find(function (x) { return x.id === id; }) : null;
    showModal(
      '<div class="modal-head"><h3>' + (a ? '编辑地址' : '新增地址') + '</h3><button class="icon-btn" onclick="A.closeModal()">✕</button></div>' +
      '<div class="modal-body form-grid">' +
      '<label>收货人<input id="addrReceiver" class="input" maxlength="50" placeholder="姓名" value="' + (a ? escapeHtml(a.receiver) : '') + '"></label>' +
      '<label>手机号<input id="addrPhone" class="input" maxlength="11" placeholder="11 位手机号" value="' + (a ? escapeHtml(a.phone) : '') + '"></label>' +
      '<label class="span-2">详细地址<input id="addrDetail" class="input" maxlength="200" placeholder="省市区 + 街道门牌号" value="' + (a ? escapeHtml(a.detail) : '') + '"></label>' +
      '<label class="checkbox span-2"><input type="checkbox" id="addrDefault"' + (a && a.defaulted ? ' checked' : '') + '> 设为默认地址</label>' +
      '</div>' +
      '<div class="modal-foot"><button class="btn btn-ghost" onclick="A.closeModal()">取消</button>' +
      '<button class="btn btn-primary" onclick="A.saveAddress(' + (a ? a.id : 'null') + ')">保存</button></div>'
    );
  }

  async function saveAddress(id) {
    const body = {
      receiver: document.getElementById('addrReceiver').value.trim(),
      phone: document.getElementById('addrPhone').value.trim(),
      detail: document.getElementById('addrDetail').value.trim(),
      defaulted: document.getElementById('addrDefault').checked,
    };
    if (!body.receiver || !body.phone || !body.detail) {
      toast('请完整填写收货人、手机号和详细地址', 'error');
      return;
    }
    if (!/^1[3-9]\d{9}$/.test(body.phone)) {
      toast('手机号格式不正确', 'error');
      return;
    }
    try {
      if (id) await api('/api/addresses/' + id, { method: 'PUT', body: body });
      else await api('/api/addresses', { method: 'POST', body: body });
      closeModal();
      toast(id ? '地址已更新' : '地址已添加');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function setDefaultAddress(id) {
    const a = state.addresses.find(function (x) { return x.id === id; });
    if (!a) return;
    try {
      await api('/api/addresses/' + id, {
        method: 'PUT',
        body: { receiver: a.receiver, phone: a.phone, detail: a.detail, defaulted: true },
      });
      toast('已设为默认地址');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function deleteAddress(id) {
    if (!confirm('确定删除这个收货地址吗？')) return;
    try {
      await api('/api/addresses/' + id, { method: 'DELETE' });
      toast('地址已删除');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  // ==================== 管理后台 ====================
  async function renderAdmin(app, query) {
    if (!requireLogin()) {
      app.innerHTML = loginPromptHtml('进入管理后台');
      return;
    }
    if (!state.user || state.user.role !== 'ADMIN') {
      app.innerHTML = emptyStateHtml('无访问权限', '该页面仅管理员可访问') +
        '<div class="center"><a class="btn btn-primary" href="#/home">回到首页</a></div>';
      return;
    }
    const tab = query.get('tab') || 'products';
    const tabsHtml = '<div class="tabs">' +
      '<a class="tab' + (tab === 'products' ? ' active' : '') + '" href="#/admin?tab=products">商品管理</a>' +
      '<a class="tab' + (tab === 'categories' ? ' active' : '') + '" href="#/admin?tab=categories">分类管理</a>' +
      '<a class="tab' + (tab === 'orders' ? ' active' : '') + '" href="#/admin?tab=orders">订单管理</a>' +
      '</div>';
    if (tab === 'categories') { await renderAdminCategories(app, tabsHtml); return; }
    if (tab === 'orders') { await renderAdminOrders(app, tabsHtml, query); return; }
    await renderAdminProducts(app, tabsHtml, query);
  }

  async function renderAdminProducts(app, tabsHtml, query) {
    const keyword = query.get('keyword') || '';
    const status = query.get('status') || '';
    const page = Math.max(1, parseInt(query.get('page') || '1', 10) || 1);
    state.adminProductQuery = { keyword: keyword, status: status, page: page };
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', '8');
    if (keyword) params.set('keyword', keyword);
    if (status) params.set('status', status);
    const data = await api('/api/admin/products?' + params.toString());
    app.innerHTML =
      '<div class="page-head"><h2 class="page-title">管理后台</h2>' +
      '<button class="btn btn-primary" onclick="A.openProductModal()">＋ 新增商品</button></div>' +
      tabsHtml +
      '<div class="filters"><div class="chips">' +
      [['', '全部状态'], ['ON_SALE', '在售'], ['OFF_SALE', '已下架']].map(function (s) {
        return '<button class="chip' + (s[0] === status ? ' active' : '') + '" onclick="A.adminProductFilter(\'status\', \'' + s[0] + '\')">' + s[1] + '</button>';
      }).join('') +
      '</div><div class="toolbar-right">' +
      '<input class="input input-sm" id="adminProductKeyword" placeholder="搜索商品名称" value="' + escapeHtml(keyword) + '"' +
      ' onkeydown="if(event.key===\'Enter\'){A.adminProductFilter(\'keyword\', this.value.trim())}">' +
      '<button class="btn btn-ghost btn-sm" onclick="A.adminProductFilter(\'keyword\', document.getElementById(\'adminProductKeyword\').value.trim())">搜索</button>' +
      '</div></div>' +
      '<div class="card table-wrap"><table class="table"><thead><tr>' +
      '<th>商品</th><th>分类</th><th>价格</th><th>库存</th><th>销量</th><th>状态</th><th class="right">操作</th>' +
      '</tr></thead><tbody>' +
      data.items.map(function (p) {
        return '<tr>' +
          '<td><div class="cell-product">' + imageTileHtml(p.imageUrl, p.name, (p.id * 47) % 360, 'table-thumb') +
          '<div><b>' + escapeHtml(p.name) + '</b><div class="muted small">#' + p.id + ' · ' + escapeHtml(p.subtitle || '') + '</div></div></div></td>' +
          '<td>' + escapeHtml(p.categoryName || '-') + '</td>' +
          '<td class="price">' + money(p.price) + '</td>' +
          '<td>' + p.stock + '</td><td>' + p.sales + '</td>' +
          '<td><span class="tag ' + (p.status === 'ON_SALE' ? 'tag-ok' : 'tag-muted') + '">' +
          (p.status === 'ON_SALE' ? '在售' : '已下架') + '</span></td>' +
          '<td class="right nowrap">' +
          '<button class="btn btn-ghost btn-sm" onclick="A.openProductModal(' + p.id + ')">编辑</button>' +
          (p.status === 'ON_SALE'
            ? '<button class="btn btn-ghost btn-sm" onclick="A.toggleProduct(' + p.id + ', false)">下架</button>'
            : '<button class="btn btn-ghost btn-sm" onclick="A.toggleProduct(' + p.id + ', true)">上架</button>') +
          '<button class="btn btn-ghost btn-sm danger" onclick="A.deleteProduct(' + p.id + ')">删除</button>' +
          '</td></tr>';
      }).join('') +
      '</tbody></table>' + (data.items.length ? '' : '<div class="small-empty">暂无商品</div>') + '</div>' +
      paginationHtml(data.page, data.totalPages, 'adminProductsPage');
  }

  async function openProductModal(id) {
    try {
      state.categories = await api('/api/categories');
      let p = null;
      if (id) p = await api('/api/admin/products/' + id);
      const options = state.categories.map(function (c) {
        return '<option value="' + c.id + '"' + (p && p.categoryId === c.id ? ' selected' : '') + '>' + escapeHtml(c.name) + '</option>';
      }).join('');
      showModal(
        '<div class="modal-head"><h3>' + (p ? '编辑商品' : '新增商品') + '</h3><button class="icon-btn" onclick="A.closeModal()">✕</button></div>' +
        '<div class="modal-body form-grid">' +
        '<label class="span-2">商品名称<input id="pfName" class="input" maxlength="100" value="' + (p ? escapeHtml(p.name) : '') + '" placeholder="最多 100 字"></label>' +
        '<label>所属分类<select id="pfCategory" class="input">' + options + '</select></label>' +
        '<label>价格（元）<input id="pfPrice" class="input" type="number" min="0.01" step="0.01" value="' + (p ? p.price : '') + '" placeholder="0.00"></label>' +
        '<label>库存<input id="pfStock" class="input" type="number" min="0" step="1" value="' + (p ? p.stock : 0) + '"></label>' +
        '<label>封面（emoji 或图片 URL）<input id="pfImage" class="input" maxlength="500" value="' + (p ? escapeHtml(p.imageUrl) : '') + '" placeholder="例如 🎧 或 https://…"></label>' +
        '<label class="span-2">副标题<input id="pfSubtitle" class="input" maxlength="200" value="' + (p ? escapeHtml(p.subtitle) : '') + '" placeholder="一句话卖点"></label>' +
        '<label class="span-2">商品描述<textarea id="pfDesc" class="input textarea" rows="4" maxlength="5000">' + (p ? escapeHtml(p.description) : '') + '</textarea></label>' +
        '</div>' +
        '<div class="modal-foot"><button class="btn btn-ghost" onclick="A.closeModal()">取消</button>' +
        '<button class="btn btn-primary" onclick="A.saveProduct(' + (p ? p.id : 'null') + ')">' + (p ? '保存修改' : '创建商品') + '</button></div>'
      );
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function saveProduct(id) {
    const body = {
      categoryId: Number(document.getElementById('pfCategory').value),
      name: document.getElementById('pfName').value.trim(),
      subtitle: document.getElementById('pfSubtitle').value.trim(),
      description: document.getElementById('pfDesc').value.trim(),
      price: Number(document.getElementById('pfPrice').value),
      stock: Number(document.getElementById('pfStock').value),
      imageUrl: document.getElementById('pfImage').value.trim(),
    };
    if (!body.name) { toast('请填写商品名称', 'error'); return; }
    if (!(body.price > 0)) { toast('价格必须大于 0', 'error'); return; }
    if (!Number.isInteger(body.stock) || body.stock < 0) { toast('库存必须是非负整数', 'error'); return; }
    try {
      if (id) await api('/api/admin/products/' + id, { method: 'PUT', body: body });
      else await api('/api/admin/products', { method: 'POST', body: body });
      closeModal();
      toast(id ? '商品已更新' : '商品已创建');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function toggleProduct(id, onSale) {
    try {
      await api('/api/admin/products/' + id + (onSale ? '/on-sale' : '/off-sale'), { method: 'POST' });
      toast(onSale ? '商品已上架' : '商品已下架');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function deleteProduct(id) {
    if (!confirm('确定删除该商品吗？删除后不可恢复，购物车中的对应商品也会被移除。')) return;
    try {
      await api('/api/admin/products/' + id, { method: 'DELETE' });
      toast('商品已删除');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  function adminProductFilter(field, value) {
    const q = Object.assign({ keyword: '', status: '', page: 1 }, state.adminProductQuery || {});
    q[field] = value;
    q.page = 1;
    const params = new URLSearchParams();
    params.set('tab', 'products');
    if (q.keyword) params.set('keyword', q.keyword);
    if (q.status) params.set('status', q.status);
    if (q.page > 1) params.set('page', String(q.page));
    go('admin?' + params.toString());
  }

  function adminProductsPage(page) {
    const q = state.adminProductQuery || {};
    const params = new URLSearchParams();
    params.set('tab', 'products');
    if (q.keyword) params.set('keyword', q.keyword);
    if (q.status) params.set('status', q.status);
    if (page > 1) params.set('page', String(page));
    go('admin?' + params.toString());
  }

  async function renderAdminCategories(app, tabsHtml) {
    const list = await api('/api/categories');
    state.categories = list;
    app.innerHTML =
      '<div class="page-head"><h2 class="page-title">管理后台</h2>' +
      '<button class="btn btn-primary" onclick="A.openCategoryModal()">＋ 新增分类</button></div>' +
      tabsHtml +
      '<div class="card table-wrap"><table class="table"><thead><tr>' +
      '<th>ID</th><th>名称</th><th>排序值</th><th>创建时间</th><th class="right">操作</th>' +
      '</tr></thead><tbody>' +
      list.map(function (c) {
        return '<tr><td>' + c.id + '</td><td><b>' + escapeHtml(c.name) + '</b></td><td>' + c.sortOrder + '</td>' +
          '<td class="muted">' + fmtTime(c.createdAt) + '</td>' +
          '<td class="right nowrap"><button class="btn btn-ghost btn-sm" onclick="A.openCategoryModal(' + c.id + ')">编辑</button>' +
          '<button class="btn btn-ghost btn-sm danger" onclick="A.deleteCategory(' + c.id + ')">删除</button></td></tr>';
      }).join('') +
      '</tbody></table></div>';
  }

  function openCategoryModal(id) {
    const c = id ? state.categories.find(function (x) { return x.id === id; }) : null;
    showModal(
      '<div class="modal-head"><h3>' + (c ? '编辑分类' : '新增分类') + '</h3><button class="icon-btn" onclick="A.closeModal()">✕</button></div>' +
      '<div class="modal-body form-col">' +
      '<label>分类名称<input id="cfName" class="input" maxlength="50" value="' + (c ? escapeHtml(c.name) : '') + '" placeholder="最多 50 字"></label>' +
      '<label>排序值（越小越靠前）<input id="cfSort" class="input" type="number" step="1" value="' + (c ? c.sortOrder : 0) + '"></label>' +
      '</div>' +
      '<div class="modal-foot"><button class="btn btn-ghost" onclick="A.closeModal()">取消</button>' +
      '<button class="btn btn-primary" onclick="A.saveCategory(' + (c ? c.id : 'null') + ')">保存</button></div>'
    );
  }

  async function saveCategory(id) {
    const name = document.getElementById('cfName').value.trim();
    const sortOrder = parseInt(document.getElementById('cfSort').value || '0', 10);
    if (!name) { toast('请填写分类名称', 'error'); return; }
    if (!Number.isInteger(sortOrder)) { toast('排序值必须是整数', 'error'); return; }
    try {
      if (id) await api('/api/admin/categories/' + id, { method: 'PUT', body: { name: name, sortOrder: sortOrder } });
      else await api('/api/admin/categories', { method: 'POST', body: { name: name, sortOrder: sortOrder } });
      closeModal();
      toast(id ? '分类已更新' : '分类已创建');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function deleteCategory(id) {
    if (!confirm('确定删除该分类吗？分类下存在商品时无法删除。')) return;
    try {
      await api('/api/admin/categories/' + id, { method: 'DELETE' });
      toast('分类已删除');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  async function renderAdminOrders(app, tabsHtml, query) {
    const status = query.get('status') || '';
    const page = Math.max(1, parseInt(query.get('page') || '1', 10) || 1);
    state.adminOrderQuery = { status: status, page: page };
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', '5');
    if (status) params.set('status', status);
    const data = await api('/api/admin/orders?' + params.toString());
    app.innerHTML =
      '<div class="page-head"><h2 class="page-title">管理后台</h2></div>' +
      tabsHtml +
      '<div class="filters"><div class="chips">' + ORDER_STATUS_TABS.map(function (t) {
        return '<a class="chip' + (t[0] === status ? ' active' : '') + '" href="#/admin?tab=orders' + (t[0] ? '&status=' + t[0] : '') + '">' + t[1] + '</a>';
      }).join('') + '</div><div class="toolbar-right"><span class="muted">共 ' + data.total + ' 笔订单</span></div></div>' +
      (data.items.length ? data.items.map(function (o) { return orderCardHtml(o, true); }).join('')
        : emptyStateHtml('暂无订单', '用户下单后会出现在这里')) +
      paginationHtml(data.page, data.totalPages, 'adminOrdersPage');
  }

  function adminOrdersPage(page) {
    const q = state.adminOrderQuery || {};
    const params = new URLSearchParams();
    params.set('tab', 'orders');
    if (q.status) params.set('status', q.status);
    if (page > 1) params.set('page', String(page));
    go('admin?' + params.toString());
  }

  async function shipOrder(orderId) {
    if (!confirm('确认该订单已发货吗？')) return;
    try {
      await api('/api/admin/orders/' + orderId + '/ship', { method: 'POST' });
      toast('已发货');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  // ==================== 登录 / 注册弹窗 ====================
  function openAuth(mode) {
    const isLogin = mode !== 'register';
    showModal(
      '<div class="modal-head"><h3>' + (isLogin ? '登录 MiniMall' : '注册新账号') + '</h3><button class="icon-btn" onclick="A.closeModal()">✕</button></div>' +
      '<div class="modal-body">' +
      '<div class="auth-tabs">' +
      '<button class="' + (isLogin ? 'active' : '') + '" onclick="A.openAuth(\'login\')">登录</button>' +
      '<button class="' + (isLogin ? '' : 'active') + '" onclick="A.openAuth(\'register\')">注册</button>' +
      '</div>' +
      '<form id="authForm" class="form-col" onsubmit="A.submitAuth(event, \'' + (isLogin ? 'login' : 'register') + '\')">' +
      '<label>用户名<input id="authUsername" class="input" autocomplete="username" placeholder="' + (isLogin ? '请输入用户名' : '3-20 位字母、数字或下划线') + '" required></label>' +
      (isLogin ? '' : '<label>昵称（选填）<input id="authNickname" class="input" maxlength="50" placeholder="怎么称呼你"></label>') +
      '<label>密码<input id="authPassword" type="password" class="input" autocomplete="' + (isLogin ? 'current-password' : 'new-password') + '" placeholder="' + (isLogin ? '请输入密码' : '6-32 位密码') + '" required></label>' +
      (isLogin ? '<p class="hint">演示账号：普通用户 demo / Demo@123，管理员 admin / Admin@123</p>' : '') +
      '<button class="btn btn-primary btn-lg btn-block" type="submit">' + (isLogin ? '登录' : '注册并登录') + '</button>' +
      '</form></div>'
    );
    const input = document.getElementById('authUsername');
    if (input) setTimeout(function () { input.focus(); }, 30);
  }

  async function submitAuth(event, mode) {
    event.preventDefault();
    const username = document.getElementById('authUsername').value.trim();
    const password = document.getElementById('authPassword').value;
    if (mode === 'register' && !/^[a-zA-Z0-9_]{3,20}$/.test(username)) {
      toast('用户名须为 3-20 位字母、数字或下划线', 'error');
      return;
    }
    if (password.length < 6) {
      toast('密码至少 6 位', 'error');
      return;
    }
    const body = { username: username, password: password };
    if (mode === 'register') {
      const nickInput = document.getElementById('authNickname');
      const nickname = nickInput ? nickInput.value.trim() : '';
      if (nickname) body.nickname = nickname;
    }
    try {
      const data = await api(mode === 'login' ? '/api/auth/login' : '/api/auth/register', { method: 'POST', body: body });
      saveAuth(data.token, data.user);
      closeModal();
      updateHeader();
      try { await refreshCart(); } catch (e) { /* 忽略 */ }
      toast(mode === 'login' ? '欢迎回来，' + data.user.nickname : '注册成功，欢迎加入 MiniMall');
      render();
    } catch (e) {
      toast(e.message, 'error');
    }
  }

  function logout() {
    clearAuth();
    updateHeader();
    toast('已退出登录');
    go('home');
  }

  // ==================== 路由渲染 ====================
  async function render() {
    const route = parseRoute();
    setActiveNav(route.name);
    const app = document.getElementById('app');
    window.scrollTo({ top: 0 });
    try {
      if (route.name === 'home') await renderHome(app, route.query);
      else if (route.name === 'product') await renderProduct(app, route.param);
      else if (route.name === 'cart') await renderCart(app);
      else if (route.name === 'orders') await renderOrders(app, route.query);
      else if (route.name === 'address') await renderAddress(app);
      else if (route.name === 'admin') await renderAdmin(app, route.query);
      else {
        app.innerHTML = emptyStateHtml('页面不存在', '回到首页继续逛逛') +
          '<div class="center"><a class="btn btn-primary" href="#/home">回到首页</a></div>';
      }
    } catch (e) {
      if (e.status === 401) {
        clearAuth();
        updateHeader();
        app.innerHTML = loginPromptHtml('继续访问');
      } else {
        app.innerHTML = emptyStateHtml('加载失败', e.message || '请稍后重试') +
          '<div class="center"><button class="btn btn-primary" onclick="A.refresh()">重试</button></div>';
      }
    }
  }

  // ==================== 启动 ====================
  async function boot() {
    document.getElementById('searchForm').addEventListener('submit', function (event) {
      event.preventDefault();
      const keyword = document.getElementById('searchInput').value.trim();
      const params = new URLSearchParams();
      if (keyword) params.set('keyword', keyword);
      const qs = params.toString();
      go('home' + (qs ? '?' + qs : ''));
    });
    document.addEventListener('keydown', function (event) {
      if (event.key === 'Escape') closeModal();
    });
    window.addEventListener('hashchange', render);

    updateHeader();
    try {
      state.categories = await api('/api/categories');
    } catch (e) {
      state.categories = [];
    }
    if (state.token) {
      try { await refreshCart(); } catch (e) { /* 令牌失效等由页面渲染时处理 */ }
    }
    await render();
  }

  // 暴露给内联事件处理器
  window.A = {
    openAuth: openAuth,
    submitAuth: submitAuth,
    closeModal: closeModal,
    overlayClick: overlayClick,
    logout: logout,
    refresh: render,
    addToCart: addToCart,
    detailAddToCart: detailAddToCart,
    buyNow: buyNow,
    stepQty: stepQty,
    setCategory: function (id) { go(homeUrl({ categoryId: id, page: 1 })); },
    setSort: function (sort) { go(homeUrl({ sort: sort, page: 1 })); },
    setKeyword: function (keyword) { go(homeUrl({ keyword: keyword, page: 1 })); },
    goHomePage: function (page) { go(homeUrl({ page: page })); },
    cartQty: cartQty,
    removeCartItem: removeCartItem,
    clearCart: clearCart,
    checkoutCart: checkoutCart,
    submitOrder: submitOrder,
    payOrder: payOrder,
    cancelOrder: cancelOrder,
    confirmOrder: confirmOrder,
    ordersPage: function (page) {
      const params = new URLSearchParams();
      if (state.ordersQuery.status) params.set('status', state.ordersQuery.status);
      if (page > 1) params.set('page', String(page));
      const qs = params.toString();
      go('orders' + (qs ? '?' + qs : ''));
    },
    openAddressModal: openAddressModal,
    saveAddress: saveAddress,
    setDefaultAddress: setDefaultAddress,
    deleteAddress: deleteAddress,
    openProductModal: openProductModal,
    saveProduct: saveProduct,
    toggleProduct: toggleProduct,
    deleteProduct: deleteProduct,
    adminProductFilter: adminProductFilter,
    adminProductsPage: adminProductsPage,
    openCategoryModal: openCategoryModal,
    saveCategory: saveCategory,
    deleteCategory: deleteCategory,
    adminOrdersPage: adminOrdersPage,
    shipOrder: shipOrder,
  };

  boot();
})();
