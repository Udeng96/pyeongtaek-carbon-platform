import { useMapStore } from '../../store/mapStore'
import GisLegend from '../gis/GisLegend'

const FACILITY_LEGEND = [
  { id: 'building', label: '그린 빌딩', iconClass: 'bg-g1-building' },
  { id: 'solar', label: '태양광 발전소', iconClass: 'bg-legend-solar-building' },
  { id: 'carbon', label: '탄소포집기', iconClass: 'bg-legend-carbon-collector' },
  { id: 'soil', label: '토양 IoT', iconClass: 'bg-legend-soil-iot' },
  { id: 'pet', label: 'PET 수거기', iconClass: 'bg-legend-pet-collector' },
  { id: 'robot', label: '수거로봇', iconClass: 'bg-legend-collect-robot' },
] as const

const CARBON_EMISSION_LAYER_IDS = ['REVIEW_LAYER_01', 'REVIEW_LAYER_02', 'REVIEW_LAYER_03', 'REVIEW_LAYER_04']

const CARBON_EMISSION_LEGEND = [
  { color: '#880E4F', label: '50,000 이상' },
  { color: '#C62828', label: '10,000 ~ 49,999' },
  { color: '#E65100', label: '5,000 ~ 9,999' },
  { color: '#F9A825', label: '0 ~ 4,999' },
  { color: '#616161', label: '정보 없음' },
]

interface GradientLegendDef {
  layerId: string
  type: 'gradient'
  gradient: string
  ticks: string[]
  unit: string
}

interface DiscreteLegendDef {
  layerId: string
  type: 'discrete'
  items: { color: string; label: string }[]
}

type LegendDef = GradientLegendDef | DiscreteLegendDef

const LAYER_LEGENDS: LegendDef[] = [
  // 탄소흡수
  {
    layerId: 'REVIEW_LAYER_05',
    type: 'gradient',
    gradient: 'linear-gradient(to right, #f7fcf5, #c7e9c0, #74c476, #238b45, #00441b)',
    ticks: ['0', '0.5', '1.2', '1.5', '2.0', '2.2+'],
    unit: 'kgC m⁻² yr⁻¹',
  },
  {
    layerId: 'REVIEW_LAYER_06',
    type: 'gradient',
    gradient: 'linear-gradient(to right, #0000ff, #00bfff, #00ff80, #ffff00, #ff8000, #ff0000)',
    ticks: ['0', '1.5', '1.9', '2.1', '7.0+'],
    unit: 'kgC m⁻² yr⁻¹',
  },
  {
    layerId: 'REVIEW_LAYER_07',
    type: 'gradient',
    gradient: 'linear-gradient(to right, #f5f2c0, #d4c840, #8fa828, #3d7518, #1a4a08)',
    ticks: ['0.0', '0.5', '1.0', '1.5', '1.9+'],
    unit: 'kgC m⁻² yr⁻¹',
  },
  {
    layerId: 'REVIEW_LAYER_08',
    type: 'gradient',
    gradient:
      'linear-gradient(to right, #0000cd, #00bfff, #00ff80, #adff2f, #ffff00, #ff4500, #8b0000)',
    ticks: ['0.0', '1.6', '2.7', '3.1', '4.8', '4.8+'],
    unit: '',
  },
  // 탄소저장(토양)
  {
    layerId: 'REVIEW_LAYER_09',
    type: 'gradient',
    gradient: 'linear-gradient(to right, #F9F871, #FDDD67, #FFAC68, #E3299A, #8200D0, #1600FF)',
    ticks: ['0', '8', '11', '13', '15+'],
    unit: 'kgC/m²',
  },
  // 탄소저장
  {
    layerId: 'REVIEW_LAYER_10',
    type: 'gradient',
    gradient: 'linear-gradient(to right, #f0faf0, #a8dba8, #52b788, #1b7a3e, #00441b)',
    ticks: ['0', '100', '500', '1,000+'],
    unit: '',
  },
  {
    layerId: 'REVIEW_LAYER_11',
    type: 'discrete',
    items: [
      { color: '#c8e6c9', label: '1 개' },
      { color: '#81c784', label: '2 개' },
      { color: '#388e3c', label: '3 개' },
      { color: '#1b5e20', label: '4 개' },
    ],
  },
  {
    layerId: 'REVIEW_LAYER_12',
    type: 'gradient',
    gradient: 'linear-gradient(to right, #0d1f0f, #1b4332, #40916c, #74c69d, #d4a373, #a0522d)',
    ticks: ['5', '10', '15', '20', '25', '30'],
    unit: 'm',
  },
]

export function MapLegend() {
  const activeLayers = useMapStore((s) => s.activeLayers)
  const facilityTabActive = useMapStore((s) => s.facilityTabActive)
  const rightPanelOpen = useMapStore((s) => s.rightPanelOpen)
  const rightPanelWidth = useMapStore((s) => s.rightPanelWidth)
  const hasBuildings = useMapStore((s) => s.visibleGreenBuildings.size > 0)
  const hasSolarPlants = useMapStore((s) => s.visibleSolarPlants.size > 0)
  const hasCarbonCollectors = useMapStore((s) => s.visibleCarbonCollectors.size > 0)
  const hasSoilIoTs = useMapStore((s) => s.visibleSoilIoTs.size > 0)
  const hasPetCollectors = useMapStore((s) => s.visiblePetCollectors.size > 0)
  const hasRobots = useMapStore((s) => s.visibleRobots.size > 0)

  const visibleFacilities = {
    building: hasBuildings,
    solar: hasSolarPlants,
    carbon: hasCarbonCollectors,
    soil: hasSoilIoTs,
    pet: hasPetCollectors,
    robot: hasRobots,
  }
  const facilityLegend = FACILITY_LEGEND.filter((item) => visibleFacilities[item.id])

  const hasCarbonEmissionLayer = CARBON_EMISSION_LAYER_IDS.some((id) => activeLayers.has(id))
  const activeLegend = LAYER_LEGENDS.find((l) => activeLayers.has(l.layerId))

  if (!hasCarbonEmissionLayer && !activeLegend) {
    return facilityTabActive && facilityLegend.length > 0 ? (
      <GisLegend items={facilityLegend} className="z-10" defaultOpen />
    ) : null
  }

  return (
    <div
      className="absolute bottom-10 z-10 bg-white rounded-lg shadow border border-gray-200 px-3 py-2.5 w-44 transition-[right] duration-500 ease-in-out"
      style={{ right: rightPanelOpen ? `calc(${rightPanelWidth} + 12px)` : '1rem' }}
    >
      <div className="mb-1.5 text-xs font-semibold text-gray-600">범례</div>

      {hasCarbonEmissionLayer && (
        <>
          <div className="text-[10px] text-gray-400 mb-1">(tonCO₂-eq/yr)</div>
          {CARBON_EMISSION_LEGEND.map(({ color, label }) => (
            <div key={label} className="flex items-center gap-2 py-0.5">
              <span className="h-3 w-3 shrink-0 rounded-full" style={{ backgroundColor: color }} />
              <span className="text-xs text-gray-600">{label}</span>
            </div>
          ))}
        </>
      )}

      {activeLegend?.type === 'gradient' && (
        <div className="w-full">
          <div className="h-3 w-full rounded" style={{ background: activeLegend.gradient }} />
          <div className="flex justify-between mt-1">
            {activeLegend.ticks.map((tick) => (
              <span key={tick} className="text-[9px] text-gray-500 leading-none">
                {tick}
              </span>
            ))}
          </div>
          {activeLegend.unit && (
            <div className="text-[9px] text-gray-400 text-center mt-1">
              단위 : {activeLegend.unit}
            </div>
          )}
        </div>
      )}

      {activeLegend?.type === 'discrete' && (
        <div>
          {activeLegend.items.map(({ color, label }) => (
            <div key={label} className="flex items-center gap-2 py-0.5">
              <span className="h-3 w-3 shrink-0 rounded-full" style={{ backgroundColor: color }} />
              <span className="text-xs text-gray-600">{label}</span>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}