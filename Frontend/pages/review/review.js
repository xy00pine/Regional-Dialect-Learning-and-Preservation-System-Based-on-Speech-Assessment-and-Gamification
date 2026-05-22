const api = require('../../utils/api.js')
const app = getApp()

Page({
  data: {
    userId: null,
    reviewList: [],
    filteredList: [],
    loading: true,
    activeFilter: 'all',
    summary: {
      total: 0,
      high: 0,
      medium: 0,
      low: 0
    }
  },

  onLoad() {
    const userId = app.globalData.userId
    if (!userId) {
      wx.showToast({ title: '请先登录', icon: 'none' })
      return
    }
    this.setData({ userId })
    this.loadReviewItems()
  },

  onShow() {
    if (this.data.userId) {
      this.loadReviewItems()
    }
  },

  loadReviewItems() {
    this.setData({ loading: true })
    api.getReviewItems(this.data.userId, 60).then(res => {
      if (res && res.code === 200) {
        const list = (res.data || []).map(item => {
          item.scoreColor = item.score < 40 ? '#ff4d4f' : item.score < 50 ? '#fa8c16' : '#faad14'
          item.priorityLabel = item.reviewPriority === 'high' ? '急需复习' : item.reviewPriority === 'medium' ? '建议复习' : '可选复习'
          item.priorityColor = item.reviewPriority === 'high' ? '#ff4d4f' : item.reviewPriority === 'medium' ? '#fa8c16' : '#52c41a'
          item.timeLabel = this.formatTime(item.lastAttemptTime)
          item.weaknessLabel = ''
          if (item.mfccScore != null && item.f0Score != null) {
            if (item.mfccScore < item.f0Score) {
              item.weaknessLabel = '发音较弱'
            } else {
              item.weaknessLabel = '声调较弱'
            }
          }
          return item
        })

        const high = list.filter(i => i.reviewPriority === 'high').length
        const medium = list.filter(i => i.reviewPriority === 'medium').length
        const low = list.filter(i => i.reviewPriority === 'low').length

        this.setData({
          reviewList: list,
          filteredList: list,
          loading: false,
          summary: { total: list.length, high, medium, low }
        })
      } else {
        this.setData({ loading: false })
      }
    }).catch(() => {
      this.setData({ loading: false })
      wx.showToast({ title: '加载失败', icon: 'none' })
    })
  },

  onFilterTap(e) {
    const filter = e.currentTarget.dataset.filter
    this.setData({ activeFilter: filter })
    let filtered
    if (filter === 'all') {
      filtered = this.data.reviewList
    } else {
      filtered = this.data.reviewList.filter(i => i.reviewPriority === filter)
    }
    this.setData({ filteredList: filtered })
  },

  onReviewTap(e) {
    const item = e.currentTarget.dataset.item
    if (item.sentenceId) {
      wx.navigateTo({
        url: `/pages/practice/sentenceLearn?sentenceId=${item.sentenceId}&dialect=${item.dialect || 'henan'}`
      })
    } else if (item.levelId) {
      wx.navigateTo({
        url: `/pages/practice/practice?levelId=${item.levelId}`
      })
    }
  },

  formatTime(timeStr) {
    if (!timeStr) return ''
    const d = new Date(timeStr)
    const m = (d.getMonth() + 1).toString().padStart(2, '0')
    const day = d.getDate().toString().padStart(2, '0')
    return `${m}-${day}`
  }
})
