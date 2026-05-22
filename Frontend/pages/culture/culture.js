const app = getApp()
const coinManager = require('../../utils/coinManager.js')
const { MATERIAL_URL, BASE_URL } = require('../../utils/api.js')
const api = require('../../utils/api.js')

const DIALECT_OPTIONS = [
  { value: 'henan', name: '河南话·商丘' },
  { value: 'sichuan', name: '四川话·新都区' },
  { value: 'wuyu', name: '吴语·上海话' },
  { value: 'yueyu', name: '粤语·荔湾区' }
]

const COIN_COST = 5

Page({
  data: {
    userId: null,
    dialect: '',
    dialectIndex: 0,
    dialectNames: DIALECT_OPTIONS.map((d) => d.name),
    dialectValues: DIALECT_OPTIONS.map((d) => d.value),
    cultures: [],
    categories: [],
    loading: false,
    progress: {
      total: 0,
      freeCount: 0,
      unlockedCount: 0,
      currentCoin: 0
    },
    showUnlockModal: false,
    showConfirmModal: false,
    selectedCulture: null,
    unlockData: null
  },

  onLoad(options) {
    const saved = app.globalData.currentDialect
    let index = 0
    if (saved) {
      const i = DIALECT_OPTIONS.findIndex((d) => d.value === saved)
      if (i >= 0) index = i
    }
    const dialect = DIALECT_OPTIONS[index].value
    this.setData({ dialect, dialectIndex: index })
    
    if (app.globalData && app.globalData.userId) {
      this.setData({ userId: app.globalData.userId })
      this.loadCoin()
      this.loadCultures()
    } else {
      this.initUser()
    }
  },

  onShow() {
    this.loadCoin()
  },

  loadCoin() {
    coinManager.getCoin().then(coin => {
      this.setData({ 
        'progress.currentCoin': coin 
      })
    })
  },

  initUser() {
    api.initUser().then(res => {
      if (res && res.code === 200 && res.data) {
        const data = res.data
        app.globalData.userId = data.userId
        coinManager.updateCoin(data.coin || 0)
        this.setData({ 
          userId: data.userId,
          'progress.currentCoin': data.coin || 0
        })
        this.loadCultures()
      }
    }).catch(() => {
      wx.showToast({ title: '登录失败', icon: 'none' })
    })
  },

  loadCultures() {
    this.setData({ loading: true })
    
    wx.request({
      method: 'GET',
      url: BASE_URL + '/culture/list',
      data: {
        userId: this.data.userId,
        dialect: this.data.dialect
      },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const cultures = (res.data.data || []).map(item => {
            if (item.videoUrl && !item.videoUrl.startsWith('http')) {
              item.videoUrl = MATERIAL_URL + item.videoUrl
            }
            item.coverUrl = item.coverUrl || ''
            if (!item.coverUrl && item.videoUrl && item.videoUrl.includes('myqcloud.com')) {
              item.coverUrl = item.videoUrl + '?ci-process=snapshot&time=0.5&format=jpg'
            }
            return item
          })
          const categories = [...new Set(cultures.map(c => c.category))];
          this.setData({ cultures, categories })
          this.loadProgress()
        } else {
          wx.showToast({ title: '加载文化视频失败', icon: 'none' })
        }
      },
      fail: () => {
        wx.showToast({ title: '网络错误', icon: 'none' })
      },
      complete: () => {
        this.setData({ loading: false })
      }
    })
  },

  loadProgress() {
    wx.request({
      method: 'GET',
      url: BASE_URL + '/culture/progress',
      data: {
        userId: this.data.userId,
        dialect: this.data.dialect
      },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const progress = res.data.data || {}
          coinManager.updateCoin(progress.currentCoin || 0)
          this.setData({ progress })
        }
      },
      fail: () => {
        console.warn('文化进度加载失败')
      }
    })
  },

  onTapCulture(e) {
    const culture = e.currentTarget.dataset.culture
    
    if (!culture.canWatch) {
      if (this.data.progress.currentCoin < COIN_COST) {
        wx.showToast({ 
          title: '方言币不足，请先学习例句', 
          icon: 'none',
          duration: 2000
        })
      } else {
        this.setData({ 
          showConfirmModal: true,
          selectedCulture: culture
        })
      }
      return
    }
    
    wx.navigateTo({
      url: '/pages/culture/cultureDetail?id=' + culture.id + 
           '&title=' + encodeURIComponent(culture.title) +
           '&videoUrl=' + encodeURIComponent(culture.videoUrl || '') +
           '&coverUrl=' + encodeURIComponent(culture.coverUrl || '')
    })
  },

  onConfirmUnlock() {
    if (!this.data.selectedCulture) return
    
    wx.request({
      method: 'POST',
      url: BASE_URL + '/culture/unlock',
      header: { 'content-type': 'application/json' },
      data: {
        userId: this.data.userId,
        cultureId: this.data.selectedCulture.id
      },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const data = res.data.data
          if (data && data.success) {
            coinManager.updateCoin(data.remainingCoin || 0)
            this.setData({
              showConfirmModal: false,
              showUnlockModal: true,
              unlockData: data,
              'progress.currentCoin': data.remainingCoin || 0
            })
            this.loadCultures()
          } else {
            wx.showToast({ 
              title: data.message || '解锁失败', 
              icon: 'none' 
            })
          }
        }
      },
      fail: () => {
        wx.showToast({ title: '网络错误', icon: 'none' })
      }
    })
  },

  onCancelUnlock() {
    this.setData({ 
      showConfirmModal: false,
      selectedCulture: null
    })
  },

  onCloseUnlockModal() {
    this.setData({ showUnlockModal: false })
    this.loadCultures()
  },

  onWatchUnlocked() {
    if (this.data.unlockData && this.data.unlockData.culture) {
      const culture = this.data.unlockData.culture
      if (culture.videoUrl && !culture.videoUrl.startsWith('http')) {
        culture.videoUrl = MATERIAL_URL + culture.videoUrl
      }
      wx.navigateTo({
        url: '/pages/culture/cultureDetail?id=' + culture.id + 
             '&title=' + encodeURIComponent(culture.title) +
             '&videoUrl=' + encodeURIComponent(culture.videoUrl || '') +
             '&coverUrl=' + encodeURIComponent(culture.coverUrl || '')
      })
    }
    this.onCloseUnlockModal()
  },

  onGoLearn() {
    wx.navigateTo({
      url: '/pages/practice/sentenceLearn?dialect=' + this.data.dialect
    })
  },

  onDialectChange(e) {
    const index = parseInt(e.detail.value, 10)
    const dialect = DIALECT_OPTIONS[index].value
    app.globalData.currentDialect = dialect
    this.setData({ dialect, dialectIndex: index })
    this.loadCultures()
  }
})
