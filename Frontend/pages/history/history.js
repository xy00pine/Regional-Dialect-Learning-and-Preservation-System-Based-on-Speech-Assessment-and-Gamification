const api = require('../../utils/api.js')
const app = getApp()

Page({
  data: {
    userId: null,
    historyList: [],
    loading: true,
    activeTab: 'all',
    days: 30
  },

  onLoad() {
    const userId = app.globalData.userId
    if (!userId) {
      wx.showToast({ title: '请先登录', icon: 'none' })
      return
    }
    this.setData({ userId })
    this.loadHistory()
  },

  onShow() {
    if (this.data.userId) {
      this.loadHistory()
    }
  },

  loadHistory() {
    this.setData({ loading: true })
    api.getScoreHistory(this.data.userId, this.data.days).then(res => {
      if (res && res.code === 200) {
        const list = (res.data || []).map(item => {
          const score = item.score || 0
          item.scoreColor = score >= 80 ? '#52c41a' : score >= 60 ? '#fa8c16' : '#ff4d4f'
          item.gradeLabel = score >= 90 ? 'A' : score >= 80 ? 'B' : score >= 60 ? 'C' : 'D'
          item.timeLabel = this.formatTime(item.createTime)
          return item
        })
        this.setData({ historyList: list, loading: false })
      } else {
        this.setData({ loading: false })
      }
    }).catch(() => {
      this.setData({ loading: false })
      wx.showToast({ title: '加载失败', icon: 'none' })
    })
  },

  switchTab(e) {
    const tab = e.currentTarget.dataset.tab
    this.setData({ activeTab: tab })
    if (tab === 'all') {
      this.setData({ days: 30 })
    } else if (tab === 'week') {
      this.setData({ days: 7 })
    } else {
      this.setData({ days: 90 })
    }
    this.loadHistory()
  },

  formatTime(timeStr) {
    if (!timeStr) return ''
    const d = new Date(timeStr)
    const m = (d.getMonth() + 1).toString().padStart(2, '0')
    const day = d.getDate().toString().padStart(2, '0')
    const h = d.getHours().toString().padStart(2, '0')
    const min = d.getMinutes().toString().padStart(2, '0')
    return `${m}-${day} ${h}:${min}`
  },

  onItemTap(e) {
    const item = e.currentTarget.dataset.item
    if (item.sentenceId) {
      wx.navigateTo({
        url: `/pages/practice/sentenceLearn?sentenceId=${item.sentenceId}&dialect=${item.matchedVariant || 'henan'}`
      })
    } else if (item.levelId) {
      wx.navigateTo({
        url: `/pages/practice/practice?levelId=${item.levelId}`
      })
    }
  },

  goReview() {
    wx.navigateTo({
      url: `/pages/review/review`
    })
  }
})
