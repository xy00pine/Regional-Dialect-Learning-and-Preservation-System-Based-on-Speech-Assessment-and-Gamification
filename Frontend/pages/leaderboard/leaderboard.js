const app = getApp()
const api = require('../../utils/api')

Page({
  data: {
    userId: null,
    type: 'study',
    activeTab: 'weekly',
    leaderboard: [],
    currentUserRank: null,
    loading: true
  },

  onLoad(options) {
    let userId = wx.getStorageSync('userId')
    if (!userId) {
      userId = app.globalData.userId
    }
    const type = options.type || 'study'
    this.setData({ userId, type })
    if (userId) {
      this.loadLeaderboard()
    }
  },

  switchTab(e) {
    const tab = e.currentTarget.dataset.tab
    this.setData({ activeTab: tab })
    this.loadLeaderboard()
  },

  loadLeaderboard() {
    this.setData({ loading: true })
    
    let apiMethod
    if (this.data.type === 'quiz') {
      apiMethod = this.data.activeTab === 'weekly' 
        ? api.getQuizWeeklyLeaderboard 
        : api.getQuizTotalLeaderboard
    } else {
      apiMethod = this.data.activeTab === 'weekly' 
        ? api.getWeeklyLeaderboard 
        : api.getTotalLeaderboard
    }
    
    apiMethod(this.data.userId).then(res => {
      if (res.code === 200 && res.data) {
        const currentUserRank = res.data.find(item => item.isCurrentUser)
        this.setData({
          leaderboard: res.data,
          currentUserRank: currentUserRank,
          loading: false
        })
      } else {
        this.setData({ loading: false })
      }
    }).catch(err => {
      console.error('加载排行榜失败', err)
      this.setData({ loading: false })
      wx.showToast({ title: '加载失败', icon: 'none' })
    })
  },

  getRankClass(rank) {
    if (rank === 1) return 'rank-gold'
    if (rank === 2) return 'rank-silver'
    if (rank === 3) return 'rank-bronze'
    return ''
  },

  onPullDownRefresh() {
    this.loadLeaderboard()
    wx.stopPullDownRefresh()
  },

  onShow() {
    this.loadLeaderboard()
  }
})
