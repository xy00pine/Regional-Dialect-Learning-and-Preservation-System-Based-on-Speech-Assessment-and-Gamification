// 请求封装 - 统一处理baseUrl拼接和空值过滤
const { config } = require('../config/env.js')

function request(options) {
  const baseUrl = config.baseUrl
  const url = options.url.startsWith('http') ? options.url : baseUrl + options.url
  
  // 过滤掉null/undefined的参数，避免后端接收到字符串"null"
  const data = options.data || {}
  const filteredData = {}
  for (const key in data) {
    if (data[key] !== null && data[key] !== undefined && data[key] !== 'null') {
      filteredData[key] = data[key]
    }
  }

  return new Promise((resolve, reject) => {
    wx.request({
      ...options,
      url,
      data: filteredData,
      success(res) {
        if (res.statusCode >= 200 && res.statusCode < 300) {
          resolve(res.data)
        } else {
          reject(new Error(res.data && res.data.message ? res.data.message : '请求失败'))
        }
      },
      fail(err) {
        reject(err)
      }
    })
  })
}

module.exports = { request }
