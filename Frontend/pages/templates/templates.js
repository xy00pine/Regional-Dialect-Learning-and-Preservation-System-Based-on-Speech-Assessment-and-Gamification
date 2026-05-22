const api = require('../../utils/api.js')

Page({
  data: {
    userId: null,
    templates: [],
    loading: false
  },

  onLoad() {
    this.ensureUser()
  },

  ensureUser() {
    const app = getApp()
    if (app.globalData.userId) {
      this.setData({ userId: app.globalData.userId })
      this.loadTemplates()
      return
    }
    api.initUser().then(res => {
      if (res && res.code === 200 && res.data) {
        const data = res.data
        app.globalData.userId = data.userId
        app.globalData.coin = data.coin
        this.setData({ userId: data.userId })
        this.loadTemplates()
      } else {
        wx.showToast({ title: '用户初始化失败', icon: 'none' })
      }
    }).catch(() => {
      wx.showToast({ title: '网络错误', icon: 'none' })
    })
  },

  loadTemplates() {
    const baseUrl = api.BASE_URL
    this.setData({ loading: true })
    wx.request({
      method: 'GET',
      url: baseUrl + '/work/templates',
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const list = (res.data.data || []).map((t) => {
            const diff = t.difficulty != null ? t.difficulty : 1
            return {
              ...t,
              difficulty: diff,
              difficultyText: diff === 3 ? '困难' : diff === 2 ? '中等' : '简单',
              progress: t.progress != null ? t.progress : 0
            }
          })
          this.setData({ templates: list })
        } else {
          wx.showToast({ title: '加载模板失败', icon: 'none' })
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

  onTapTemplate(e) {
    const tpl = e.currentTarget.dataset.tpl
    wx.navigateTo({
      url:
        '/pages/upload/upload?templateId=' +
        tpl.id +
        '&title=' +
        encodeURIComponent(tpl.title || '') +
        '&scriptText=' +
        encodeURIComponent(tpl.scriptText || '')
    })
  }
})

