const app = getApp()
const coinManager = require('../../utils/coinManager.js')
const api = require('../../utils/api.js')

Page({
  data: {
    userId: null,
    coin: 0,
    profile: {
      id: null,
      nickname: '方言学员',
      avatar_url: null,
      level_name: 'Lv.1 语言学徒',
      check_in_days: 0,
      coin: 0,
      badge_count: 0
    },
    originalNickname: '',
    showNicknameModal: false,
    showWechatNicknameModal: false,
    showCustomNicknameModal: false,
    wechatNickname: '',
    customNickname: '',
    badges: [
      { id: 1, name: '解锁称号', icon: '🏅' },
      { id: 2, name: '解锁称号', icon: '🏅' },
      { id: 3, name: '解锁称号', icon: '🏅' },
      { id: 4, name: '解锁称号', icon: '🏅' }
    ],
    unreadCount: 0,
    activeTab: 'weekly',
    leaderboard: [],
    currentUserRank: null,
    loading: true,
    checkedIn: false,
    streakDays: 0,
    dailyTasks: [],
    dailyAllDone: false,
    completedCount: 0,
    phoneBound: false,
    phoneDisplay: ''
  },

  onLoad() {
    this.loadProfile()
    this.loadUnreadCount()
    this.loadCheckInStatus()
    this.loadDailyTasks()
  },

  onShow() {
    this.setData({
      userId: app.globalData.userId
    })
    this.loadCoin()
    this.loadProfile()
    this.loadBadges()
    this.loadLeaderboard()
    this.loadPhoneStatus()
  },

  loadCoin() {
    coinManager.getCoin().then(coin => {
      this.setData({ 
        coin: coin,
        'profile.coin': coin
      })
    })
  },

  loadProfile() {
    const baseUrl = api.BASE_URL
    const materialUrl = api.MATERIAL_URL
    const userId = app.globalData.userId
    if (!userId) {
      this.setData({ profile: this._defaultProfile() })
      return
    }
    wx.request({
      method: 'GET',
      url: baseUrl + '/user/profile',
      data: { userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const profile = res.data.data || this._defaultProfile()
          if (profile.avatar_url && !profile.avatar_url.startsWith('http') && !profile.avatar_url.startsWith('wxfile://')) {
            profile.avatar_url = materialUrl + profile.avatar_url
          }
          coinManager.updateCoin(profile.coin || 0)
          this.setData({ 
            profile: profile,
            coin: profile.coin || 0,
            originalNickname: profile.nickname || '方言学员'
          })
        } else {
          this.setData({ profile: this._defaultProfile() })
        }
      },
      fail: () => {
        this.setData({ profile: this._defaultProfile() })
      }
    })
  },

  _defaultProfile() {
    return {
      id: app.globalData.userId,
      nickname: '方言学员',
      avatar_url: null,
      level: 1,
      level_name: 'Lv.1 语言学徒',
      check_in_days: 0,
      coin: coinManager.getCoinSync(),
      badge_count: 0
    }
  },

  loadBadges() {
    const baseUrl = api.BASE_URL
    const userId = app.globalData.userId
    if (!userId) {
      this.setData({ badges: this._placeholderBadges() })
      return
    }
    wx.request({
      method: 'GET',
      url: baseUrl + '/user/badges',
      data: { userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const list = res.data.data || []
          this.setData({ badges: list.length > 0 ? list : this._placeholderBadges() })
        } else {
          this.setData({ badges: this._placeholderBadges() })
        }
      },
      fail: () => {
        this.setData({ badges: this._placeholderBadges() })
      }
    })
  },

  _placeholderBadges() {
    return [
      { id: 1, name: '解锁称号', icon: '🏅' },
      { id: 2, name: '解锁称号', icon: '🏅' },
      { id: 3, name: '解锁称号', icon: '🏅' },
      { id: 4, name: '解锁称号', icon: '🏅' }
    ]
  },

  loadUnreadCount() {
    const baseUrl = api.BASE_URL
    const userId = app.globalData.userId
    if (!userId) return
    wx.request({
      method: 'GET',
      url: baseUrl + '/user/unread-count',
      data: { userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const n = res.data.data != null ? res.data.data : 0
          this.setData({ unreadCount: typeof n === 'number' ? n : 0 })
        }
      }
    })
  },

  loadLeaderboard() {
    this.setData({ loading: true })
    
    const apiMethod = this.data.activeTab === 'weekly' 
      ? api.getWeeklyLeaderboard 
      : api.getTotalLeaderboard
    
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

  switchTab(e) {
    const tab = e.currentTarget.dataset.tab
    this.setData({ activeTab: tab })
    this.loadLeaderboard()
  },

  goToLeaderboard() {
    wx.navigateTo({ url: '/pages/leaderboard/leaderboard' })
  },

  onSettings() {
    wx.showToast({ title: '敬请期待', icon: 'none' })
  },

  onStatsTap() {
    wx.navigateTo({ url: '/pages/stats/stats?userId=' + app.globalData.userId })
  },

  onHistoryTap() {
    wx.navigateTo({ url: '/pages/history/history' })
  },

  loadPhoneStatus() {
    const userId = app.globalData.userId
    if (!userId) return
    wx.request({
      method: 'GET',
      url: api.BASE_URL + '/user/phone-status',
      data: { userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const data = res.data.data || {}
          this.setData({
            phoneBound: data.bound || false,
            phoneDisplay: data.phone || ''
          })
        }
      }
    })
  },

  onGetPhoneNumber(e) {
    if (e.detail.errMsg !== 'getPhoneNumber:ok') {
      wx.showToast({ title: '需要授权才能绑定', icon: 'none' })
      return
    }
    const userId = app.globalData.userId
    if (!userId) {
      wx.showToast({ title: '请先登录', icon: 'none' })
      return
    }
    const phoneCode = e.detail.code
    if (!phoneCode) {
      wx.showToast({ title: '获取手机号失败', icon: 'none' })
      return
    }
    wx.request({
      method: 'POST',
      url: api.BASE_URL + '/user/bind-phone',
      data: { userId, code: phoneCode },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const phone = res.data.data.phone || ''
          this.setData({ phoneBound: true, phoneDisplay: phone })
          wx.showToast({ title: '绑定成功', icon: 'success' })
        } else {
          wx.showToast({ title: (res.data && res.data.message) || '绑定失败', icon: 'none' })
        }
      },
      fail: () => {
        wx.showToast({ title: '绑定失败', icon: 'none' })
      }
    })
  },

  onBadgeMore() {
    wx.navigateTo({ url: '/pages/achievement/achievement' })
  },

  onBadgeTap(e) {
    const dataset = e.currentTarget.dataset
    const name = dataset.name || '未知成就'
    const desc = dataset.desc || ''
    const unlocked = dataset.unlocked
    const reward = dataset.reward

    if (unlocked) {
      wx.showModal({
        title: name,
        content: (desc ? desc + '\n' : '') + '奖励：' + (reward || 0) + '方言币',
        showCancel: false,
        confirmText: '太棒了'
      })
    } else {
      wx.showModal({
        title: name,
        content: (desc ? desc + '\n' : '') + '继续努力即可解锁！',
        showCancel: false,
        confirmText: '加油'
      })
    }
  },

  onMenuTap(e) {
    const key = e.currentTarget.dataset.key
    if (key === 'wallet' || key === 'plan' || key === 'notification' || key === 'privacy') {
      wx.showToast({ title: '敬请期待', icon: 'none' })
    }
  },

  onChooseAvatar(e) {
    const { avatarUrl } = e.detail
    if (avatarUrl) {
      this.setData({ 'profile.avatar_url': avatarUrl })
      this.uploadAvatar(avatarUrl)
    }
  },

  onNicknameInput(e) {
    this.setData({ 'profile.nickname': e.detail.value })
  },

  onNicknameTap() {
    this.setData({ showNicknameModal: true })
  },

  closeNicknameModal() {
    this.setData({ showNicknameModal: false })
  },

  onUseWechatNickname() {
    this.setData({ 
      showNicknameModal: false,
      showWechatNicknameModal: true,
      wechatNickname: ''
    })
  },

  closeWechatNicknameModal() {
    this.setData({ showWechatNicknameModal: false, wechatNickname: '' })
  },

  onWechatNicknameChange(e) {
    this.setData({ wechatNickname: e.detail.value })
  },

  confirmWechatNickname() {
    const nickname = this.data.wechatNickname.trim()
    if (!nickname) {
      wx.showToast({ title: '请选择微信昵称', icon: 'none' })
      return
    }
    this.saveNickname(nickname)
    this.setData({ showWechatNicknameModal: false, wechatNickname: '' })
  },

  onCustomNickname() {
    this.setData({ 
      showNicknameModal: false,
      showCustomNicknameModal: true,
      customNickname: ''
    })
  },

  closeCustomNicknameModal() {
    this.setData({ showCustomNicknameModal: false, customNickname: '' })
  },

  onCustomNicknameInput(e) {
    this.setData({ customNickname: e.detail.value })
  },

  confirmCustomNickname() {
    const nickname = this.data.customNickname.trim()
    if (!nickname || nickname.length < 2) {
      wx.showToast({ title: '昵称至少2个字符', icon: 'none' })
      return
    }
    if (nickname.length > 12) {
      wx.showToast({ title: '昵称最多12个字符', icon: 'none' })
      return
    }
    this.saveNickname(nickname)
    this.setData({ showCustomNicknameModal: false, customNickname: '' })
  },

  saveNickname(nickname) {
    const userId = app.globalData.userId
    if (!userId) {
      wx.showToast({ title: '请先登录', icon: 'none' })
      return
    }

    wx.request({
      method: 'GET',
      url: api.BASE_URL + '/user/check-nickname',
      data: { nickname },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          if (res.data.data && res.data.data.exists) {
            wx.showToast({ title: '该昵称已被使用', icon: 'none' })
          } else {
            this.doSaveNickname(nickname)
          }
        } else {
          this.doSaveNickname(nickname)
        }
      },
      fail: () => {
        this.doSaveNickname(nickname)
      }
    })
  },

  doSaveNickname(nickname) {
    const userId = app.globalData.userId
    wx.request({
      method: 'POST',
      url: api.BASE_URL + '/user/profile',
      data: { userId, nickname },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ 
            'profile.nickname': nickname,
            originalNickname: nickname
          })
          wx.showToast({ title: '设置成功', icon: 'success' })
        } else {
          wx.showToast({ title: '设置失败', icon: 'none' })
        }
      },
      fail: () => {
        wx.showToast({ title: '设置失败', icon: 'none' })
      }
    })
  },

  onNicknameBlur(e) {
    const newNickname = e.detail.value.trim()
    const originalNickname = this.data.originalNickname
    
    if (!newNickname) {
      wx.showToast({ title: '昵称不能为空', icon: 'none' })
      this.setData({ 'profile.nickname': originalNickname })
      return
    }
    
    if (newNickname === originalNickname) {
      return
    }
    
    this.saveNickname(newNickname)
  },

  onNicknameChange(e) {
    const newNickname = e.detail.value.trim()
    const originalNickname = this.data.originalNickname
    
    if (!newNickname) {
      wx.showToast({ title: '昵称不能为空', icon: 'none' })
      this.setData({ 'profile.nickname': originalNickname })
      return
    }
    
    if (newNickname === originalNickname) {
      return
    }
    
    this.saveNickname(newNickname)
  },

  uploadAvatar(tempFilePath) {
    const userId = app.globalData.userId
    if (!userId) return

    wx.uploadFile({
      url: api.BASE_URL + '/user/avatar',
      filePath: tempFilePath,
      name: 'avatar',
      formData: { userId: String(userId) },
      success: (res) => {
        try {
          const data = typeof res.data === 'string' ? JSON.parse(res.data) : res.data
          if (data.code === 200 && data.data && data.data.avatarUrl) {
            let avatarUrl = data.data.avatarUrl
            if (!avatarUrl.startsWith('http')) {
              avatarUrl = api.MATERIAL_URL + avatarUrl
            }
            this.setData({ 'profile.avatar_url': avatarUrl })
            console.log('Avatar uploaded:', avatarUrl)
          }
        } catch (e) {
          console.error('Parse avatar response failed:', e)
        }
      },
      fail: (err) => {
        console.error('Upload avatar failed:', err)
      }
    })
  },

  updateUserProfile(data) {
    const userId = app.globalData.userId
    if (!userId) return

    wx.request({
      method: 'POST',
      url: api.BASE_URL + '/user/profile',
      data: { userId, ...data },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          if (data.nickname) {
            this.setData({ originalNickname: data.nickname })
          }
          wx.showToast({ title: '修改成功', icon: 'success' })
          console.log('Profile updated:', res.data)
        } else {
          wx.showToast({ title: '修改失败', icon: 'none' })
        }
      },
      fail: (err) => {
        console.error('Update profile failed:', err)
        wx.showToast({ title: '修改失败', icon: 'none' })
      }
    })
  },

  loadCheckInStatus() {
    const userId = app.globalData.userId
    if (!userId) return
    api.getCheckInStatus(userId).then(res => {
      if (res.code === 200 && res.data) {
        this.setData({
          checkedIn: res.data.checkedIn || false,
          streakDays: res.data.streakDays || 0
        })
      }
    }).catch(() => {})
  },

  onCheckIn() {
    const userId = app.globalData.userId
    if (!userId) return
    if (this.data.checkedIn) {
      wx.showToast({ title: '今日已签到', icon: 'none' })
      return
    }
    api.checkIn(userId).then(res => {
      if (res.code === 200 && res.data) {
        this.setData({ checkedIn: true, streakDays: res.data.streakDays != null ? res.data.streakDays : this.data.streakDays + 1 })
        wx.showToast({ title: '签到成功！+' + (res.data.coinEarned || 2) + '方言币', icon: 'success' })
        this.loadCoin()
        this.loadProfile()
        this.loadDailyTasks()
      } else {
        wx.showToast({ title: res.message || '签到失败', icon: 'none' })
      }
    }).catch(() => {
      wx.showToast({ title: '签到失败', icon: 'none' })
    })
  },

  loadDailyTasks() {
    const userId = app.globalData.userId
    if (!userId) return
    api.getDailyTasks(userId).then(res => {
      if (res.code === 200 && res.data) {
        const tasks = res.data || []
        const allDone = tasks.length > 0 && tasks.every(t => t.isCompleted)
        const completedCount = tasks.filter(t => t.isCompleted).length
        this.setData({ dailyTasks: tasks, dailyAllDone: allDone, completedCount: completedCount })
      }
    }).catch(() => {})
  },

  onClaimTask(e) {
    const userId = app.globalData.userId
    const taskId = e.currentTarget.dataset.id
    if (!userId || !taskId) return
    api.claimDailyTaskReward(userId, taskId).then(res => {
      if (res.code === 200) {
        wx.showToast({ title: '领取成功！', icon: 'success' })
        this.loadDailyTasks()
        this.loadCoin()
      } else {
        wx.showToast({ title: res.message || '领取失败', icon: 'none' })
      }
    }).catch(() => {
      wx.showToast({ title: '领取失败', icon: 'none' })
    })
  }
})
