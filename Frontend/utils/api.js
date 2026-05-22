// API接口汇总 - 所有后端接口的调用封装
const { request } = require('./request.js')
const { config } = require('../config/env.js')

const BASE_URL = config.baseUrl
const MATERIAL_URL = config.materialUrl
const COS_URL = config.cosUrl || ''

// 微信登录，拿code换userId
function wxLogin() {
  return new Promise((resolve, reject) => {
    wx.login({
      success(res) {
        if (res.code) {
          resolve(res.code)
        } else {
          reject(new Error('wx.login failed: ' + (res.errMsg || 'unknown error')))
        }
      },
      fail(err) {
        reject(err)
      }
    })
  })
}

// 自动登录：wx.login拿code -> 后端换userId+coin
async function initUser() {
  try {
    const code = await wxLogin()
    return await request({
      method: 'POST',
      url: '/user/login',
      data: { code },
      header: { 'content-type': 'application/json' }
    })
  } catch (e) {
    console.error('login error:', e)
    return null
  }
}

// 关卡列表
function getLevelList(userId) {
  return request({
    method: 'GET',
    url: '/level/list',
    data: userId != null ? { userId } : {}
  })
}

// 关卡发音评测（上传录音+评分+发币+更新进度）
function submitPronunciation(userId, levelId, tempFilePath) {
  return new Promise((resolve, reject) => {
    const baseUrl = config.baseUrl
    const url = baseUrl + '/pronunciation/submit'

    wx.uploadFile({
      url,
      filePath: tempFilePath || '',
      name: 'audio',
      formData: {
        userId: String(userId),
        levelId: String(levelId)
      },
      success(res) {
        try {
          const data = typeof res.data === 'string' ? JSON.parse(res.data) : res.data
          if (data.code === 200) {
            resolve(data.data)
          } else {
            reject(new Error(data.message || 'submit failed'))
          }
        } catch (e) {
          reject(e)
        }
      },
      fail: reject
    })
  })
}

// 例句列表
function getSentenceList(userId, dialect, variant, difficulty) {
  const data = { userId, dialect }
  if (variant) data.variant = variant
  if (difficulty) data.difficulty = difficulty
  return request({
    method: 'GET',
    url: '/sentence/list',
    data
  })
}

// 听音辨义 - 获取题目
function getListenMeaningQuiz(dialect) {
  return request({
    method: 'GET',
    url: '/quiz/listen-meaning',
    data: dialect ? { dialect } : {}
  })
}

// 听音辨义 - 提交答案
function submitListenMeaningAnswer(userId, sentenceId, selectedText, durationMs) {
  return request({
    method: 'POST',
    url: '/quiz/listen-meaning/submit',
    header: { 'content-type': 'application/x-www-form-urlencoded' },
    data: {
      userId,
      sentenceId,
      selectedText,
      durationMs
    }
  })
}

// 答题列表
function getQuizList(type, difficulty) {
  return request({
    method: 'GET',
    url: '/quiz/list',
    data: { type, difficulty }
  })
}

// 答题提交
function submitQuizAnswer(userId, quizId, selectedOption, durationMs) {
  return request({
    method: 'POST',
    url: '/quiz/submit',
    header: { 'content-type': 'application/x-www-form-urlencoded' },
    data: { userId, quizId, selectedOption, durationMs }
  })
}

// 随机拉一道题
function getRandomQuiz(type) {
  return request({
    method: 'GET',
    url: '/quiz/random',
    data: type ? { type } : {}
  })
}

// 答题统计
function getQuizStats(userId) {
  return request({
    method: 'GET',
    url: '/quiz/stats',
    data: { userId }
  })
}

// 用户信息
function getUserProfile(userId) {
  return request({
    method: 'GET',
    url: '/user/profile',
    data: { userId }
  })
}

// 方言文化列表
function getCultureList(dialect) {
  return request({
    method: 'GET',
    url: '/culture/list',
    data: dialect ? { dialect } : {}
  })
}

// 方言文化详情
function getCultureDetail(id) {
  return request({
    method: 'GET',
    url: '/culture/detail',
    data: { id }
  })
}

// 成就列表
function getAchievements(userId) {
  return request({
    method: 'GET',
    url: '/achievement/list',
    data: { userId }
  })
}

// 方言挑战评测（上传录音）
function submitChallenge(userId, sentenceId, dialect, tempFilePath) {
  return new Promise((resolve, reject) => {
    const url = BASE_URL + '/challenge/evaluate'
    wx.uploadFile({
      url,
      filePath: tempFilePath || '',
      name: 'audio',
      formData: {
        userId: String(userId),
        sentenceId: String(sentenceId),
        dialect: dialect
      },
      success(res) {
        try {
          const data = typeof res.data === 'string' ? JSON.parse(res.data) : res.data
          if (data.code === 200) {
            resolve(data)
          } else {
            reject(new Error(data.message || 'evaluate failed'))
          }
        } catch (e) {
          reject(e)
        }
      },
      fail: reject
    })
  })
}

// 已解锁的方言变体
function getUnlockedVariants(userId) {
  return request({
    method: 'GET',
    url: '/challenge/unlocked',
    data: { userId }
  })
}

// 发音评分历史
function getScoreHistory(userId, days = 30) {
  return request({
    method: 'GET',
    url: '/pronunciation/history',
    data: { userId, days }
  })
}

// 某例句的评分历史
function getSentenceHistory(userId, sentenceId) {
  return request({
    method: 'GET',
    url: '/pronunciation/sentence-history',
    data: { userId, sentenceId }
  })
}

// 评分趋势
function getScoreTrend(userId) {
  return request({
    method: 'GET',
    url: '/pronunciation/trend',
    data: { userId }
  })
}

// 周排行
function getWeeklyLeaderboard(userId) {
  return request({
    method: 'GET',
    url: '/leaderboard/weekly',
    data: { userId }
  })
}

// 总排行
function getTotalLeaderboard(userId) {
  return request({
    method: 'GET',
    url: '/leaderboard/total',
    data: { userId }
  })
}

// 答题周排行
function getQuizWeeklyLeaderboard(userId) {
  return request({
    method: 'GET',
    url: '/leaderboard/quiz/weekly',
    data: { userId }
  })
}

// 答题总排行
function getQuizTotalLeaderboard(userId) {
  return request({
    method: 'GET',
    url: '/leaderboard/quiz/total',
    data: { userId }
  })
}

// 方言地图进度
function getRegionProgress(userId, dialect) {
  return request({
    method: 'GET',
    url: '/dialect-map/progress',
    data: { userId, dialect }
  })
}

// 每日任务列表
function getDailyTasks(userId) {
  return request({
    method: 'GET',
    url: '/daily-task/list',
    data: { userId }
  })
}

// 领取任务奖励
function claimDailyTaskReward(userId, taskId) {
  return request({
    method: 'POST',
    url: '/daily-task/claim',
    data: { userId, taskId }
  })
}

// 签到
function checkIn(userId) {
  return request({
    method: 'POST',
    url: '/checkin/do',
    data: { userId }
  })
}

// 签到状态
function getCheckInStatus(userId) {
  return request({
    method: 'GET',
    url: '/checkin/status',
    data: { userId }
  })
}

// 雷达图数据
function getStatsRadar(userId) {
  return request({
    method: 'GET',
    url: '/stats/radar',
    data: { userId }
  })
}

// 薄弱点分析
function getWeaknessAnalysis(userId) {
  return request({
    method: 'GET',
    url: '/stats/weakness',
    data: { userId }
  })
}

// 待复习项
function getReviewItems(userId, threshold) {
  return request({
    method: 'GET',
    url: '/pronunciation/review',
    data: { userId, threshold: threshold || 60 }
  })
}

module.exports = {
  request,
  BASE_URL,
  MATERIAL_URL,
  COS_URL,
  getBaseUrl: () => config.baseUrl,
  getMaterialUrl: () => config.materialUrl,
  getCosUrl: () => config.cosUrl,
  initUser,
  getLevelList,
  submitPronunciation,
  getSentenceList,
  getListenMeaningQuiz,
  submitListenMeaningAnswer,
  getQuizList,
  submitQuizAnswer,
  getRandomQuiz,
  getQuizStats,
  getUserProfile,
  getCultureList,
  getCultureDetail,
  getAchievements,
  submitChallenge,
  getUnlockedVariants,
  getScoreHistory,
  getSentenceHistory,
  getScoreTrend,
  getWeeklyLeaderboard,
  getTotalLeaderboard,
  getQuizWeeklyLeaderboard,
  getQuizTotalLeaderboard,
  getRegionProgress,
  getDailyTasks,
  claimDailyTaskReward,
  checkIn,
  getCheckInStatus,
  getStatsRadar,
  getWeaknessAnalysis,
  getReviewItems
}
