import { create } from 'zustand'
import type { Viewer } from 'cesium'
import { GREEN_BUILDINGS } from '../data/greenBuildings'

export type MapType = 'satellite' | 'normal' | 'dark' | 'hillshade'
export type MeasureMode = 'none' | 'distance' | 'area' | 'height'

interface MapStore {
  map: Viewer | null
  activeLayers: Set<string>
  loadingLayers: Set<string>
  mapType: MapType
  measureMode: MeasureMode
  isCompassMode: boolean
  is3DView: boolean
  lod1Opacity: number
  resetViewFlag: number
  visibleGreenBuildings: Set<string>
  facilityTabActive: boolean
  rightPanelOpen: boolean
  rightPanelWidth: string
  setRightPanelOpen: (v: boolean, width?: string) => void
  setMap: (map: Viewer | null) => void
  toggleLayer: (layerId: string) => void
  isLayerActive: (layerId: string) => boolean
  setLayerLoading: (layerId: string, loading: boolean) => void
  isLoading: () => boolean
  setMapType: (type: MapType) => void
  setMeasureMode: (mode: MeasureMode) => void
  setCompassMode: (v: boolean) => void
  set3DView: (v: boolean) => void
  setLod1Opacity: (v: number) => void
  resetView: () => void
  setGreenBuildingVisible: (code: string, visible: boolean) => void
  setAllGreenBuildingsVisible: (visible: boolean, codes?: string[]) => void
  setFacilityTabActive: (v: boolean) => void
  selectedBuildingCode: string | null
  setSelectedBuildingCode: (code: string | null) => void
  clearActiveLayers: () => void
  selectedAbsorptionRegion: string | null
  setSelectedAbsorptionRegion: (region: string | null) => void
  selectedSoilRegion: string | null
  setSelectedSoilRegion: (region: string | null) => void
  treePoint: { lon: number; lat: number } | null
  setTreePoint: (point: { lon: number; lat: number } | null) => void
  selectedTreeRegion: string | null
  setSelectedTreeRegion: (region: string | null) => void
  selectedPetCode: string | null
  setSelectedPetCode: (code: string | null) => void
  selectedSolarPlantSeq: string | null
  setSelectedSolarPlantSeq: (seq: string | null) => void
  visiblePetCollectors: Set<string>
  setPetCollectorVisible: (code: string, visible: boolean) => void
  setAllPetCollectorsVisible: (visible: boolean, codes?: string[]) => void
  visibleRobots: Set<string>
  setRobotVisible: (code: string, visible: boolean) => void
  setAllRobotsVisible: (visible: boolean, codes?: string[]) => void
  visibleSolarPlants: Set<string>
  setSolarPlantVisible: (seq: string, visible: boolean) => void
  setAllSolarPlantsVisible: (visible: boolean, seqs?: string[]) => void
  visibleCarbonCollectors: Set<string>
  setCarbonCollectorVisible: (id: string, visible: boolean) => void
  setAllCarbonCollectorsVisible: (visible: boolean, ids?: string[]) => void
  visibleSoilIoTs: Set<string>
  setSoilIoTVisible: (id: string, visible: boolean) => void
  setAllSoilIoTsVisible: (visible: boolean, ids?: string[]) => void
}

export const useMapStore = create<MapStore>((set, get) => ({
  map: null,
  activeLayers: new Set(),
  loadingLayers: new Set(),
  mapType: 'normal',
  measureMode: 'none',
  isCompassMode: false,
  is3DView: false,
  lod1Opacity: 1,
  resetViewFlag: 0,
  visibleGreenBuildings: new Set(GREEN_BUILDINGS.map((b) => b.complexCode)),
  facilityTabActive: false,
  rightPanelOpen: false,
  rightPanelWidth: '25rem',
  setRightPanelOpen: (v, width = '25rem') => set({ rightPanelOpen: v, rightPanelWidth: width }),

  setMap: (map) => set({ map }),

  toggleLayer: (layerId) =>
    set((state) => {
      // 이미 활성화된 레이어 클릭 시 해제
      if (state.activeLayers.has(layerId)) {
        const next = new Set(state.activeLayers)
        next.delete(layerId)
        const loadingNext = new Set(state.loadingLayers)
        loadingNext.delete(layerId)
        return { activeLayers: next, loadingLayers: loadingNext }
      }
      // 새 레이어 선택 시 기존 레이어 모두 해제 후 단일 선택
      return { activeLayers: new Set([layerId]), loadingLayers: new Set() }
    }),

  isLayerActive: (layerId) => get().activeLayers.has(layerId),

  setLayerLoading: (layerId, loading) =>
    set((state) => {
      const next = new Set(state.loadingLayers)
      if (loading) next.add(layerId)
      else next.delete(layerId)
      return { loadingLayers: next }
    }),

  isLoading: () => get().loadingLayers.size > 0,

  setMapType: (type) => set({ mapType: type }),
  setMeasureMode: (mode) => set({ measureMode: mode }),
  setCompassMode: (v) => set({ isCompassMode: v }),
  set3DView: (v) => set({ is3DView: v }),
  setLod1Opacity: (v) => set({ lod1Opacity: v }),
  resetView: () =>
    set((state) => ({
      measureMode: 'none' as MeasureMode,
      isCompassMode: false,
      is3DView: false,
      activeLayers: new Set<string>(),
      loadingLayers: new Set<string>(),
      resetViewFlag: state.resetViewFlag + 1,
    })),

  setGreenBuildingVisible: (code, visible) =>
    set((state) => {
      const next = new Set(state.visibleGreenBuildings)
      if (visible) next.add(code)
      else next.delete(code)
      return {
        visibleGreenBuildings: next,
        selectedBuildingCode:
          state.selectedBuildingCode && next.has(state.selectedBuildingCode)
            ? state.selectedBuildingCode
            : null,
      }
    }),
  setAllGreenBuildingsVisible: (visible, codes) =>
    set((state) => {
      const next = visible
        ? new Set(codes ?? GREEN_BUILDINGS.map((b) => b.complexCode))
        : new Set<string>()
      return {
        visibleGreenBuildings: next,
        selectedBuildingCode:
          state.selectedBuildingCode && next.has(state.selectedBuildingCode)
            ? state.selectedBuildingCode
            : null,
      }
    }),

  setFacilityTabActive: (v) => set({ facilityTabActive: v }),
  selectedBuildingCode: null,
  setSelectedBuildingCode: (code) => set({ selectedBuildingCode: code }),
  clearActiveLayers: () => set({ activeLayers: new Set(), loadingLayers: new Set() }),
  selectedAbsorptionRegion: null,
  setSelectedAbsorptionRegion: (region) => set({ selectedAbsorptionRegion: region }),
  selectedSoilRegion: null,
  setSelectedSoilRegion: (region) => set({ selectedSoilRegion: region }),
  treePoint: null,
  setTreePoint: (point) => set({ treePoint: point }),
  selectedTreeRegion: null,
  setSelectedTreeRegion: (region) => set({ selectedTreeRegion: region }),
  selectedPetCode: null,
  setSelectedPetCode: (code) => set({ selectedPetCode: code }),
  selectedSolarPlantSeq: null,
  setSelectedSolarPlantSeq: (seq) => set({ selectedSolarPlantSeq: seq }),
  visiblePetCollectors: new Set<string>(),
  setPetCollectorVisible: (code, visible) =>
    set((state) => {
      const next = new Set(state.visiblePetCollectors)
      if (visible) next.add(code)
      else next.delete(code)
      return {
        visiblePetCollectors: next,
        selectedPetCode:
          state.selectedPetCode && next.has(state.selectedPetCode) ? state.selectedPetCode : null,
      }
    }),
  setAllPetCollectorsVisible: (visible, codes) =>
    set((state) => {
      const next = visible ? new Set(codes ?? []) : new Set<string>()
      return {
        visiblePetCollectors: next,
        selectedPetCode:
          state.selectedPetCode && next.has(state.selectedPetCode) ? state.selectedPetCode : null,
      }
    }),
  visibleRobots: new Set<string>(),
  setRobotVisible: (code, visible) =>
    set((state) => {
      const next = new Set(state.visibleRobots)
      if (visible) next.add(code)
      else next.delete(code)
      return { visibleRobots: next }
    }),
  setAllRobotsVisible: (visible, codes) =>
    set({ visibleRobots: visible ? new Set(codes ?? []) : new Set<string>() }),
  visibleSolarPlants: new Set<string>(),
  setSolarPlantVisible: (seq, visible) =>
    set((state) => {
      const next = new Set(state.visibleSolarPlants)
      if (visible) next.add(seq)
      else next.delete(seq)
      return {
        visibleSolarPlants: next,
        selectedSolarPlantSeq:
          state.selectedSolarPlantSeq && next.has(state.selectedSolarPlantSeq)
            ? state.selectedSolarPlantSeq
            : null,
      }
    }),
  setAllSolarPlantsVisible: (visible, seqs) =>
    set((state) => {
      const next = visible ? new Set(seqs ?? []) : new Set<string>()
      return {
        visibleSolarPlants: next,
        selectedSolarPlantSeq:
          state.selectedSolarPlantSeq && next.has(state.selectedSolarPlantSeq)
            ? state.selectedSolarPlantSeq
            : null,
      }
    }),
  visibleCarbonCollectors: new Set<string>(),
  setCarbonCollectorVisible: (id, visible) =>
    set((state) => {
      const next = new Set(state.visibleCarbonCollectors)
      if (visible) next.add(id)
      else next.delete(id)
      return { visibleCarbonCollectors: next }
    }),
  setAllCarbonCollectorsVisible: (visible, ids) =>
    set({ visibleCarbonCollectors: visible ? new Set(ids ?? []) : new Set<string>() }),
  visibleSoilIoTs: new Set<string>(),
  setSoilIoTVisible: (id, visible) =>
    set((state) => {
      const next = new Set(state.visibleSoilIoTs)
      if (visible) next.add(id)
      else next.delete(id)
      return { visibleSoilIoTs: next }
    }),
  setAllSoilIoTsVisible: (visible, ids) =>
    set({ visibleSoilIoTs: visible ? new Set(ids ?? []) : new Set<string>() }),
}))
