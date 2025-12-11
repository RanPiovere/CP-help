import axios from 'axios'

const API_BASE = import.meta.env.VITE_API_URL || '/api'

const axiosAuth = axios.create({
  baseURL: API_BASE
})

axiosAuth.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

export interface RiasecProfile {
  realistic: number
  investigative: number
  artistic: number
  social: number
  enterprising: number
  conventional: number
}

export interface Profession {
  id: number
  name: string
  description: string
  skills: string[]
  riasecProfile: RiasecProfile
  avgSalary: number
  demandScore: number
  workType: string
  educationRequired: string
}

export interface ProfessionMatch {
  profession: Profession
  matchPercentage: number
  riasecMatch: number
  skillsMatch: number
}

export interface MatchResult {
  userProfile: RiasecProfile
  matches: ProfessionMatch[]
}

export interface RiasecQuestion {
  id: number
  text: string
  category: string
}

export interface RiasecAnswer {
  questionId: number
  score: number
}

export interface UserQuestionnaire {
  interests: string[]
  skills: string[]
  education: string
  desiredSalary: number
  workConditions: string[]
  riasecAnswers: RiasecAnswer[]
}

export interface UserResponse {
  id: number
  email: string
  name: string
  emailVerified: boolean
}

export interface AuthResponse {
  token: string
  user: UserResponse
}

export interface MessageResponse {
  message: string
}

export const api = {
  getQuestions: async (): Promise<RiasecQuestion[]> => {
    const res = await axios.get(`${API_BASE}/questions`)
    return res.data
  },

  getProfessions: async (): Promise<Profession[]> => {
    const res = await axios.get(`${API_BASE}/professions`)
    return res.data
  },

  matchProfessions: async (questionnaire: UserQuestionnaire): Promise<MatchResult> => {
    const res = await axios.post(`${API_BASE}/match`, questionnaire)
    return res.data
  },

  compareProfessions: async (ids: number[]): Promise<Profession[]> => {
    const res = await axios.get(`${API_BASE}/compare?ids=${ids.join(',')}`)
    return res.data
  }
}

export const authApi = {
  register: async (email: string, password: string, name: string): Promise<AuthResponse> => {
    const res = await axios.post(`${API_BASE}/auth/register`, { email, password, name })
    return res.data
  },

  login: async (email: string, password: string): Promise<AuthResponse> => {
    const res = await axios.post(`${API_BASE}/auth/login`, { email, password })
    return res.data
  },

  googleAuth: async (idToken: string): Promise<AuthResponse> => {
    const res = await axios.post(`${API_BASE}/auth/google`, { idToken })
    return res.data
  },

  verifyEmail: async (token: string): Promise<MessageResponse> => {
    const res = await axios.post(`${API_BASE}/auth/verify-email`, { token })
    return res.data
  },

  resendVerification: async (email: string): Promise<MessageResponse> => {
    const res = await axios.post(`${API_BASE}/auth/resend-verification`, { email })
    return res.data
  },

  me: async (): Promise<UserResponse> => {
    const res = await axiosAuth.get(`${API_BASE}/auth/me`)
    return res.data
  }
}
