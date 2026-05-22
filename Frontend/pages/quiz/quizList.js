const api = require('../../utils/api')

const ENTRY_DEFS = [
  { gameType: 'quick', title: '极速应答', desc: '60秒词汇大挑战', icon: '⚡', apiType: '词汇翻译' },
  { gameType: 'listen', title: '听音辨意', desc: '考验你的听力敏锐度', icon: '🎵', apiType: '听音辨意' },
  { gameType: 'chain', title: '方言接龙', desc: '和各地考友在线PK', icon: '🧩', apiType: '接龙' },
  { gameType: 'challenge', title: '方言挑战', desc: '识别你的方言变体', icon: '🏆', apiType: '挑战' }
]

Page({
  data: {
    userId: null,
    activeTab: 'weekly',
    leaderboard: [],
    currentUserRank: null,
    stats: { totalWins: 0, maxStreak: 0 },
    entries: ENTRY_DEFS.map((e) => ({ ...e, bestScore: null })),
    loading: true
  },

  onLoad() {
    this.ensureUser()
  },

  ensureUser() {
    const app = getApp()
    if (app.globalData.userId) {
      this.setData({ userId: app.globalData.userId })
      this.loadLeaderboard()
      this.loadStats()
      this.loadBestScores()
      return
    }
    api.initUser().then(res => {
      if (res && res.code === 200 && res.data) {
        const data = res.data
        app.globalData.userId = data.userId
        app.globalData.coin = data.coin
        this.setData({ userId: data.userId })
        this.loadLeaderboard()
        this.loadStats()
        this.loadBestScores()
      } else {
        wx.showToast({ title: '用户初始化失败', icon: 'none' })
      }
    }).catch(() => {
      wx.showToast({ title: '网络错误', icon: 'none' })
    })
  },

  switchTab(e) {
    const tab = e.currentTarget.dataset.tab
    this.setData({ activeTab: tab })
    this.loadLeaderboard()
  },

  loadLeaderboard() {
    this.setData({ loading: true })
    
    const apiMethod = this.data.activeTab === 'weekly' 
      ? api.getQuizWeeklyLeaderboard 
      : api.getQuizTotalLeaderboard
    
    apiMethod(this.data.userId).then(res => {
      if (res.code === 200 && res.data) {
        const top3 = res.data.slice(0, 3)
        const currentUserRank = res.data.find(item => item.isCurrentUser)
        this.setData({
          leaderboard: top3,
          currentUserRank: currentUserRank,
          loading: false
        })
      } else {
        this.setData({ loading: false })
      }
    }).catch(err => {
      console.error('加载排行榜失败', err)
      this.setData({ loading: false })
    })
  },

  loadStats() {
    wx.request({
      method: 'GET',
      url: api.BASE_URL + '/quiz/stats',
      data: { userId: this.data.userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const d = res.data.data || {}
          this.setData({
            stats: {
              totalWins: d.totalWins != null ? d.totalWins : 0,
              maxStreak: d.maxStreak != null ? d.maxStreak : 0
            }
          })
        }
      },
      fail: () => {}
    })
  },

  loadBestScores() {
    wx.request({
      method: 'GET',
      url: api.BASE_URL + '/quiz/best-scores',
      data: { userId: this.data.userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const best = res.data.data || {}
          const entries = ENTRY_DEFS.map((e) => {
            let score = null
            if (e.apiType && best[e.apiType] != null) {
              score = best[e.apiType]
            } else if (best[e.gameType] != null) {
              score = best[e.gameType]
            } else if (e.gameType === 'listen' && best['听音辨意'] != null) {
              score = best['听音辨意']
            }
            return { ...e, bestScore: score }
          })
          this.setData({ entries })
        } else {
          this.setData({ entries: ENTRY_DEFS.map((e) => ({ ...e, bestScore: null })) })
        }
      },
      fail: () => {
        this.setData({ entries: ENTRY_DEFS.map((e) => ({ ...e, bestScore: null })) })
      }
    })
  },

  onTapEntry(e) {
    const entry = e.currentTarget.dataset.entry
    
    if (entry.gameType === 'quick') {
      wx.navigateTo({
        url:
          '/pages/quiz/speedAnswer?gameType=' +
          encodeURIComponent(entry.gameType) +
          '&type=' +
          encodeURIComponent(entry.apiType || '') +
          '&title=' +
          encodeURIComponent(entry.title || '')
      })
    } else if (entry.gameType === 'listen') {
      wx.navigateTo({
        url:
          '/pages/quiz/listenMeaning?dialect=' +
          encodeURIComponent(entry.dialect || '')
      })
    } else if (entry.gameType === 'chain') {
      wx.navigateTo({
        url: '/pages/quiz/solitaire?dialect=henan'
      })
    } else if (entry.gameType === 'challenge') {
      wx.navigateTo({
        url: '/pages/challenge/challenge?dialect=henan'
      })
    } else {
      wx.navigateTo({
        url:
          '/pages/quiz/quizQuestions?gameType=' +
          encodeURIComponent(entry.gameType) +
          '&type=' +
          encodeURIComponent(entry.apiType || '') +
          '&title=' +
          encodeURIComponent(entry.title || '')
      })
    }
  },

  goToLeaderboard() {
    wx.navigateTo({ url: '/pages/leaderboard/leaderboard?type=quiz' })
  },

  onShow() {
    if (this.data.userId) {
      this.loadLeaderboard()
    }
  }
})
