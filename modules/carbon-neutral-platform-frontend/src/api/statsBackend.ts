import axios from 'axios'
import { useQuery } from '@tanstack/react-query'
import type { MonitoringFacility } from '../components/monitoring/monitoringColors'

// ─── 공통 타입 ────────────────────────────────────────────────────────────────

export interface SeriesItem {
  name: string
  data: number[]
}

// ─── 에너지 ───────────────────────────────────────────────────────────────────

export interface EnergyTabStats {
  goalValue: string
  goalUnit: string
  achieveRate: number
  achieveRateDisplay: string
  totalGwh: string
  perAreaKwh: string
  independenceRate: string
}

export interface EnergyStatsData {
  productionSeries: SeriesItem[]
  consumptionSeries: SeriesItem[]
  tableRows: Record<string, string>[]
  productionStats: EnergyTabStats
  consumptionStats: EnergyTabStats
}

export const fetchEnergyStats = async (): Promise<EnergyStatsData> => {
  const { data } = await axios.get<EnergyStatsData>('/api/stats/energy')
  return data
}

export const useEnergyStats = () =>
  useQuery({ queryKey: ['stats', 'energy'], queryFn: fetchEnergyStats, staleTime: 10 * 60 * 1000 })

// ─── 순환(자원수거) ───────────────────────────────────────────────────────────

export interface LocationItem {
  name: string
  value: number
  pct: number
  color: string
}

export interface CirculationStatsData {
  summary: { totalCollection: string; totalInput: string; co2Reduction: string }
  chartData: number[]
  chartLabels: string[]
  tableRows: Record<string, string>[]
}

export interface CirculationParams {
  machineCodes: string[]
  from: string | null
  to: string | null
  periodType: 'daily' | 'monthly' | 'yearly'
}

export const fetchCirculationStats = async (
  params: CirculationParams,
): Promise<CirculationStatsData> => {
  const { data } = await axios.get<CirculationStatsData>('/api/stats/circulation', {
    params: {
      machineCodes: params.machineCodes.join(','),
      from: params.from ?? undefined,
      to: params.to ?? undefined,
      periodType: params.periodType,
    },
  })
  return data
}

export const useCirculationStats = (params: CirculationParams) =>
  useQuery({
    queryKey: [
      'stats',
      'circulation',
      params.machineCodes.join(','),
      params.from,
      params.to,
      params.periodType,
    ],
    queryFn: () => fetchCirculationStats(params),
    staleTime: 5 * 60 * 1000,
    enabled: params.machineCodes.length > 0,
  })

// ─── 시민참여 ─────────────────────────────────────────────────────────────────

export interface ProjectItem {
  name: string
  value: number
  pct: number
  label: string
  unit?: string | null
  color: string
}

export interface CitizenStatsParams {
  from?: string
  to?: string
  projects?: string[]
}

export interface CitizenStatsData {
  summary: { citizenCount: number; totalRewards: number }
  citizenStats: { activityCount: string; participantCount: string }
  rewardStats: { totalPoints: string }
  citizenProjects: ProjectItem[]
  rewardProjects: ProjectItem[]
  citizenSeries: SeriesItem[]
  rewardSeries: SeriesItem[]
  citizenTableRows: Record<string, string>[]
  rewardTableRows: Record<string, string>[]
}

export const fetchCitizenStats = async (
  params: CitizenStatsParams = {},
): Promise<CitizenStatsData> => {
  const { data } = await axios.get<CitizenStatsData>('/api/stats/citizen', {
    params: { ...params, projects: params.projects?.join(',') },
  })
  return data
}

export const useCitizenStats = (params: CitizenStatsParams = {}) =>
  useQuery({
    queryKey: ['stats', 'citizen', params],
    queryFn: () => fetchCitizenStats(params),
    staleTime: 10 * 60 * 1000,
  })

// ─── 홈 대시보드 ──────────────────────────────────────────────────────────────

export interface CitizenParticipationData {
  year: number
  citizenCount: number
  totalRewards: number
}

export const useCitizenParticipation = (year?: number) =>
  useQuery({
    queryKey: ['stats', 'citizen-participation', year],
    queryFn: async () => {
      const { data } = await axios.get<CitizenParticipationData>(
        '/api/stats/citizen-participation',
        { params: { year } },
      )
      if (year !== undefined && data.year !== year)
        throw new Error('조회 연도가 응답과 일치하지 않습니다')
      return data
    },
    staleTime: 5 * 60 * 1000,
  })

export interface HomeStatsData {
  achievementRate?: number
  dataHealth: {
    total: string
    normal: string
    normalBadge: string
    error: string
    inactive: string
  }
  citizenParticipation: { citizenCount: string; totalRewards: string }
  resourceCirculation: { co2Reduction: string; recyclingWeight: string; wasteWeight: string }
  energyIndependence: { rate: string }
  carbonReduction: { value: string }
}

export const fetchHomeStats = async (): Promise<HomeStatsData> => {
  const { data } = await axios.get<HomeStatsData>('/api/stats/home')
  return data
}

export const useHomeStats = () =>
  useQuery({ queryKey: ['stats', 'home'], queryFn: fetchHomeStats, staleTime: 10 * 60 * 1000 })

// ─── 데이터 건강도 ────────────────────────────────────────────────────────────

export interface DataHealthData {
  year?: number
  status?: string
  total: number | null
  normal: number | null
  /** 정상 비율 (예: "20.0%"). 장비가 없으면 null */
  normalBadge: string | null
  error: number | null
  inactive: number | null
}

export const useDataHealth = (year?: number) =>
  useQuery({
    queryKey: ['stats', 'data-health', year],
    queryFn: async () => {
      const { data } = await axios.get<DataHealthData>('/api/stats/data-health', {
        params: { year },
      })
      if (year !== undefined && data.year !== year)
        throw new Error('조회 연도가 응답과 일치하지 않습니다')
      return data
    },
    staleTime: 5 * 60 * 1000,
  })

// ─── 에너지 자립률 ────────────────────────────────────────────────────────────
export interface EnergyIndependenceData {
  year: number
  /** 재생에너지 생산량 (TJ) */
  production: number
  /** 총 에너지 소비량 (TJ) */
  consumption: number
  /** 자립률 (%). 소비량이 0이면 null */
  rate: number | null
}

export const useEnergyIndependence = (year?: number) =>
  useQuery({
    queryKey: ['stats', 'energy-independence', year],
    queryFn: async () => {
      const { data } = await axios.get<EnergyIndependenceData>('/api/stats/energy-independence', {
        params: { year },
      })
      if (year !== undefined && data.year !== year)
        throw new Error('조회 연도가 응답과 일치하지 않습니다')
      return data
    },
    staleTime: 10 * 60 * 1000,
  })

// ─── 탄소 배출 추가 ───────────────────────────────────────────────────────────

export interface EmissionsExtraData {
  /** 소비량 집계 연도. 증감률은 이 연도의 전년 같은 기간과 비교한 값이다 */
  energyYear: number
  /** 평택 BEMS 건물 올해 누적 소비량 (TJ) */
  energyTotalGwh: string
  /** 전년 같은 기간 대비 증감률. 비교 대상이 없으면 null */
  energyTotalCompare: string | null
  emissionTarget: { rate: string; target: string; current: string }
}

export const fetchEmissionsExtra = async (): Promise<EmissionsExtraData> => {
  const { data } = await axios.get<EmissionsExtraData>('/api/stats/emissions-extra')
  return data
}

export const useEmissionsExtra = () =>
  useQuery({
    queryKey: ['stats', 'emissions-extra'],
    queryFn: fetchEmissionsExtra,
    staleTime: 10 * 60 * 1000,
  })

// ─── 탄소 흡수 추가 ───────────────────────────────────────────────────────────

export interface AbsorptionExtraData {
  carbonCapture: string
}

export const fetchAbsorptionExtra = async (): Promise<AbsorptionExtraData> => {
  const { data } = await axios.get<AbsorptionExtraData>('/api/stats/absorption-extra')
  return data
}

export const useAbsorptionExtra = () =>
  useQuery({
    queryKey: ['stats', 'absorption-extra'],
    queryFn: fetchAbsorptionExtra,
    staleTime: 10 * 60 * 1000,
  })

// ─── 탄소 저감 ────────────────────────────────────────────────────────────────

export interface ReductionTableRow {
  label: string
  isTotal?: boolean
  values: string[]
}

export interface ReductionTableGroup {
  years: string[]
  rows: ReductionTableRow[]
}

export interface ReductionStatsData {
  totalReduction: string
  renewableEnergy: { value: string; compareValue: string }
  greenReuse: { wasteWeight: string; co2Reduction: string; compareValue: string }
  reductionGoal: { target: string; buildingCount: string; greenReuseCount: string }
  reductionGoalTable: ReductionTableGroup[]
  reductionBySource: { source: string; value: number }[]
  reductionTableRows: Record<string, string>[]
}

export const fetchReductionStats = async (): Promise<ReductionStatsData> => {
  const { data } = await axios.get<ReductionStatsData>('/api/stats/reduction')
  return data
}

export const useReductionStats = () =>
  useQuery({
    queryKey: ['stats', 'reduction'],
    queryFn: fetchReductionStats,
    staleTime: 10 * 60 * 1000,
  })

// ─── 경기도 시·군 배출량·저감량 비교 ─────────────────────────────────────────

export interface SigunComparisonItem {
  sigunNm: string
  emission: number
}

export interface SigunComparisonData {
  items: SigunComparisonItem[]
}

export const fetchSigunComparison = async (): Promise<SigunComparisonData> => {
  const { data } = await axios.get<SigunComparisonData>('/api/carbon/home/sigun-emission')
  return data
}

export const useSigunComparison = () =>
  useQuery({
    queryKey: ['stats', 'sigun-comparison'],
    queryFn: fetchSigunComparison,
    staleTime: 10 * 60 * 1000,
  })

// ─── 데이터 모니터링 ──────────────────────────────────────────────────────────

export interface MonitoringHeatmapRow {
  label: string
  type: string
  yIndex: number
  values: number[]
}

export interface MonitoringResourceItem {
  id?: string
  /** 히트맵 열·지도 마커를 고르는 장비 종류 */
  type: MonitoringFacility
  receivedAt?: string | null
  name: string
  location: string
  time: string
  desc: string
  status: 'normal' | 'error' | 'no-receive'
  lng: number | null
  lat: number | null
}

export interface MonitoringStatsData {
  summary: { total: string; normal: string; error: string; inactive: string; normalBadge?: string }
  heatmap: { columns: string[]; rows: MonitoringHeatmapRow[] }
  resourceList: MonitoringResourceItem[]
}

export type MonitoringParams = {
  from?: string
  to?: string
  periodType?: 'daily' | 'daily' | 'monthly' | 'yearly'
}

export const fetchMonitoringStats = async (
  params: MonitoringParams = {},
): Promise<MonitoringStatsData> => {
  const { data } = await axios.get<MonitoringStatsData>('/api/stats/monitoring', { params })
  return data
}

export const useMonitoringStats = (params: MonitoringParams = {}) =>
  useQuery({
    queryKey: ['stats', 'monitoring', params.from, params.to, params.periodType],
    queryFn: () => fetchMonitoringStats(params),
    staleTime: 10 * 60 * 1000,
  })

// ─── G4 PET 수거기 ────────────────────────────────────────────────────────────

export interface PetCollector {
  id: string
  name: string
  addr: string
  lat: number
  lon: number
  serialNo: string
  todayCount: number
  totalCount: number
}

export const fetchPetCollectors = async (): Promise<PetCollector[]> => {
  const { data } = await axios.get<PetCollector[]>('/api/stats/pet-collectors')
  return data
}

export const usePetCollectors = () =>
  useQuery({
    queryKey: ['stats', 'pet-collectors'],
    queryFn: fetchPetCollectors,
    staleTime: 30 * 60 * 1000,
  })

// ─── G4 수거로봇 ──────────────────────────────────────────────────────────────

/**
 * 수거로봇 현재 상태. 페트랑이 주는 건 ID·위치·상태뿐이라 이름도 주소도 없다.
 *
 * live=false 는 이번 호출에 안 잡힌 로봇(미수신)이고, 값은 저장된 마지막 수신분이다.
 * lastKnownPosition=true 는 위치가 지금 값이 아니라 마지막으로 받은 값이라는 뜻이다.
 * 미수신이거나, 수신이어도 위치만 못 받은 경우다 — 판단은 서버가 한다.
 */
export interface Robot {
  id: string
  name: string
  lat: number | null
  lon: number | null
  status: 'MOVING' | 'STOPPED' | 'STANDBY' | 'CHARGING' | 'OFFLINE' | 'UNKNOWN'
  battery: number | null
  charging: boolean | null
  docked: boolean | null
  updatedAt: string | null
  live: boolean
  lastKnownPosition: boolean
}

export const fetchRobots = async (): Promise<Robot[]> => {
  const { data } = await axios.get<Robot[]>('/api/stats/robots')
  return data
}

/**
 * 다른 시설 목록(staleTime 30분)과 달리 로봇은 움직인다.
 * 서버가 15초 캐시를 들고 있으므로 그보다 자주 물어볼 이유가 없다.
 */
export const useRobots = () =>
  useQuery({
    queryKey: ['stats', 'robots'],
    queryFn: fetchRobots,
    staleTime: 15 * 1000,
    refetchInterval: 15 * 1000,
  })

export interface PetEmissionAmount {
  value: number
  unit: string
}

export interface PetEmissions {
  incinerationWeight: PetEmissionAmount
  co2Emission: PetEmissionAmount
  ch4Emission: PetEmissionAmount
  n2oEmission: PetEmissionAmount
  totalCo2Equivalent: PetEmissionAmount
}

export interface PetCarbonReduction {
  machineCode: string
  date: string
  cumulativeFrom: string
  today: PetEmissions | null
  cumulative: PetEmissions | null
}

export const usePetCarbonReduction = (machineCode: string) =>
  useQuery({
    queryKey: ['petlang', 'carbon-reduction', machineCode],
    queryFn: async () => {
      const { data } = await axios.get<PetCarbonReduction>(
        '/api/petlang/collection/carbon-reduction',
        {
          params: { machineCode },
        },
      )
      return data
    },
    enabled: !!machineCode,
    staleTime: 60 * 1000,
  })

export interface PetLiveStats {
  machineCode: string
  todayQuantity: number | null
  todayWeight: number | null
  cumulativeQuantity: number
}

export const usePetLiveStats = (machineCode: string) =>
  useQuery({
    queryKey: ['petlang', 'live', machineCode],
    queryFn: async () => {
      const { data } = await axios.get<PetLiveStats>('/api/petlang/collection/sync/live', {
        params: { machineCode },
      })
      return data
    },
    enabled: !!machineCode,
    staleTime: 60 * 1000,
  })

export interface PetYearlyTotalStats {
  source: 'DB'
  lastSyncedAt: string | null
  status: 'STORED' | 'NO_DATA'
  year: number
  totalQuantity: number
  totalWeightKg: number
  /** 소각대체 온실가스 감축량 (tCO₂eq) */
  co2Reduction: number | null
}

export const usePetYearlyTotalStats = (year?: number) =>
  useQuery({
    queryKey: ['petlang', 'yearly-total', year],
    queryFn: async () => {
      const { data } = await axios.get<PetYearlyTotalStats>(
        '/api/petlang/collection/sync/yearly-total',
        { params: { year } },
      )
      if (year !== undefined && data.year !== year)
        throw new Error('조회 연도가 응답과 일치하지 않습니다')
      return data
    },
    staleTime: 5 * 60 * 1000,
  })

// ─── G3 탄소포집기 ────────────────────────────────────────────────────────────

export interface CarbonCollector {
  id: string
  name: string
  /** IoT 플랫폼이 좌표를 주지 않는 장비가 있다 */
  lat: number | null
  lon: number | null
  modelId: string
  status: string
  useYn: string
}

export const fetchCarbonCollectors = async (): Promise<CarbonCollector[]> => {
  const { data } = await axios.get<CarbonCollector[]>('/api/stats/carbon-collectors')
  return data
}

export const useCarbonCollectors = () =>
  useQuery({
    queryKey: ['stats', 'carbon-collectors'],
    queryFn: fetchCarbonCollectors,
    staleTime: 30 * 60 * 1000,
  })

// ─── G3 토양IoT ───────────────────────────────────────────────────────────────

export interface SoilIoT {
  id: string
  name: string
  /** IoT 플랫폼이 좌표를 주지 않는 장비가 있다 */
  lat: number | null
  lon: number | null
  modelId: string
  status: string
  useYn: string
}

export const fetchSoilIoTs = async (): Promise<SoilIoT[]> => {
  const { data } = await axios.get<SoilIoT[]>('/api/stats/soil-iots')
  return data
}

export const useSoilIoTs = () =>
  useQuery({
    queryKey: ['stats', 'soil-iots'],
    queryFn: fetchSoilIoTs,
    staleTime: 30 * 60 * 1000,
  })

export interface G3LatestData {
  id: string
  name: string
  modelId: string
  receivedAt: string | null
  reportDate: string | null
  hasData: boolean
  values: Record<string, unknown>
}

export const useG3Latest = (id: string) =>
  useQuery({
    queryKey: ['g3', 'latest', id],
    queryFn: async () => {
      const { data } = await axios.get<G3LatestData>(
        `/api/g3/devices/${encodeURIComponent(id)}/latest`,
      )
      return data
    },
    enabled: Boolean(id),
    staleTime: 60_000,
    refetchInterval: 60_000,
  })
