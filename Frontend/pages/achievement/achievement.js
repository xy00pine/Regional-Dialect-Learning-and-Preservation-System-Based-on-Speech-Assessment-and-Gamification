const app = getApp()
const api = require('../../utils/api')

Page({
  data: {
    userId: null,
    achievements: [],
    loading: true,
    totalUnlocked: 0,
    totalAchievements: 0,
    totalCoinReward: 0,
    categories: [
      { key: 'score_count', name: '勤学苦练', icon: '📚' },
      { key: 'score_high', name: '发音高手', icon: '🎯' },
      { key: 'variant_collect', name: '方言探索', icon: '🗺️' },
      { key: 'streak_days', name: '坚持不懈', icon: '🔥' }
    ]
  },

  onLoad() {
    if (app.globalData && app.globalData.userId) {
      this.setData({ userId: app.globalData.userId })
      this.loadAchievements()
    } else {
      this.setData({ loading: false })
    }
  },

  onShow() {
    if (this.data.userId) {
      this.loadAchievements()
    }
  },

  loadAchievements() {
    this.setData({ loading: true })
    
    api.getAchievements(this.data.userId).then(res => {
      if (res.code === 200 && res.data) {
        const achievements = res.data
        const totalUnlocked = achievements.filter(a => a.unlocked).length
        const totalCoinReward = achievements
          .filter(a => a.unlocked)
          .reduce((sum, a) => sum + (a.coinReward || 0), 0)

        const categorized = {}
        const categoryUnlocked = {}
        this.data.categories.forEach(cat => {
          const items = achievements.filter(a => {
            const code = a.code || ''
            if (cat.key === 'score_count') return code.startsWith('first_') || code.startsWith('practice_')
            if (cat.key === 'score_high') return code.startsWith('score_')
            if (cat.key === 'variant_collect') return code.startsWith('variant_')
            if (cat.key === 'streak_days') return code.startsWith('streak_')
            return false
          })
          categorized[cat.key] = items
          categoryUnlocked[cat.key] = items.filter(a => a.unlocked).length
        })

        this.setData({
          achievements: achievements,
          totalUnlocked: totalUnlocked,
          totalAchievements: achievements.length,
          totalCoinReward: totalCoinReward,
          categorized: categorized,
          categoryUnlocked: categoryUnlocked,
          loading: false
        })
      }
    }).catch(err => {
      console.error('加载成就失败', err)
      this.setData({ loading: false })
    })
  },

  getProgressPercent(progress, target) {
    if (!target || target === 0) return 0
    return Math.min(100, Math.round((progress / target) * 100))
  }
})
