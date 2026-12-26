import { useEffect, useState } from 'react'
import { BoundingSphere, Cartesian3, HeadingPitchRange } from 'cesium'
import { useGreenBuildings } from '../../../hooks/useGreenBuildings'
import { useSolarPlants } from '../../../hooks/useSolarPlants'
import {
  usePetCollectors,
  useCarbonCollectors,
  useSoilIoTs,
  useRobots,
} from '../../../api/statsBackend'
import { useMapStore } from '../../../store/mapStore'
import FacilityItem from './item/FacilityItem'

export interface FacilitySubItem {
  label: string
  checked: boolean
}

export interface CategoryItem {
  label?: string
  labelTooltip?: string
  checked?: boolean
  description?: string
  facilities: FacilitySubItem[]
}

interface Category {
  id: string
  label: string
  icon: string
  iconBgColor: string
  checked: boolean
  expanded: boolean
  description: string
  items: CategoryItem[]
}

const EMPTY_FACILITIES: never[] = []

const INITIAL_CATEGORIES: Category[] = [
  {
    id: 'G1',
    label: '그린 빌딩',
    icon: 'bg-g1-building',
    iconBgColor: '#714CC7',
    checked: true,
    expanded: false,
    description:
      '그린 빌딩은 ZEB 및 그린리모델링 건물과 신재생 에너지설비를 통한 탄소 배출량 절감을 실현하는 시설물입니다.',
    items: [
      { label: '건물', facilities: [] },
      { label: '태양광', facilities: [] },
    ],
  },
  {
    id: 'G3',
    label: '그린 포레스트',
    icon: 'bg-g3-forest',
    iconBgColor: '#A2772D',
    checked: false,
    expanded: false,
    description:
      '그린 포레스트는 탄소 저장·흡수를 책임지는 수목과 토양, 도시숲을 관측하고 관리하는 시설물입니다.',
    items: [
      {
        label: '탄소포집기',
        labelTooltip:
          '탄소포집기는 발전소, 제철소 등 산업 현장이나 대기 중에서 이산화탄소를 선택적으로 흡수·분리하여 포집하는 장치입니다.',
        checked: false,
        facilities: [],
      },
      {
        label: '토양 IoT',
        labelTooltip:
          '토양 IoT 우측에 설명 툴팁 버튼 제공 "IoT센서 정보를 통해 토양의 기본 정보와 함유된 성분 정보를 수집하는 장치입니다.',
        checked: false,
        facilities: [],
      },
    ],
  },
  {
    id: 'G4',
    label: '그린 리유즈',
    icon: 'bg-g4-reuse',
    iconBgColor: '#2DA140',
    checked: false,
    expanded: false,
    description: '그린 리유즈는 AI로 재활용품 회수·선별·운송을 최적화하는 자원순환 사업입니다.',
    items: [
      {
        label: 'PET 수거기',
        labelTooltip:
          '버려지는 패트병을 AI 기술로 자동 선별하고 부피를 압축해 고품질 자원으로 되살려 탄소 발자국을 줄이는 스마트 수거함입니다.',
        checked: false,
        facilities: [],
      },
      {
        label: '수거로봇',
        labelTooltip:
          '수거 거점 사이를 자율주행으로 오가며 재활용품을 실어 나르는 로봇입니다. 현재 위치와 수신 상태를 보여줍니다.',
        checked: false,
        facilities: [],
      },
    ],
  },
]

function FacilitySelectBox({ defaultSelected = true }: { defaultSelected?: boolean }) {
  const { data: buildings = EMPTY_FACILITIES } = useGreenBuildings()
  const { data: plants = EMPTY_FACILITIES } = useSolarPlants()
  const { data: petCollectors = EMPTY_FACILITIES } = usePetCollectors()
  const { data: carbonCollectors = EMPTY_FACILITIES } = useCarbonCollectors()
  const { data: soilIoTs = EMPTY_FACILITIES } = useSoilIoTs()
  const { data: robots = EMPTY_FACILITIES } = useRobots()
  const [categories, setCategories] = useState<Category[]>(() =>
    defaultSelected
      ? INITIAL_CATEGORIES
      : INITIAL_CATEGORIES.map((category) => ({
          ...category,
          checked: false,
          items: category.items.map((item) => ({
            ...item,
            checked: false,
            facilities: item.facilities.map((facility) => ({ ...facility, checked: false })),
          })),
        })),
  )
  const {
    setAllGreenBuildingsVisible,
    setGreenBuildingVisible,
    setAllSolarPlantsVisible,
    setSolarPlantVisible,
    setAllPetCollectorsVisible,
    setPetCollectorVisible,
    setAllCarbonCollectorsVisible,
    setCarbonCollectorVisible,
    setAllSoilIoTsVisible,
    setSoilIoTVisible,
    setAllRobotsVisible,
    setRobotVisible,
  } = useMapStore()

  // 건물 목록 로드
  useEffect(() => {
    const codes = buildings.map((b) => b.complexCode)
    setCategories((prev) =>
      prev.map((c) => {
        if (c.id !== 'G1') return c
        return {
          ...c,
          items: c.items.map((item, i) =>
            i === 0
              ? {
                  ...item,
                  facilities: buildings.map((b) => ({ label: b.name, checked: defaultSelected })),
                }
              : item,
          ),
        }
      }),
    )
    setAllGreenBuildingsVisible(defaultSelected, codes)
  }, [buildings, setAllGreenBuildingsVisible, defaultSelected])

  // 태양광 발전소 목록 로드
  useEffect(() => {
    const seqs = plants.map((p) => p.plantSeq.toString())
    setCategories((prev) =>
      prev.map((c) => {
        if (c.id !== 'G1') return c
        return {
          ...c,
          items: c.items.map((item, i) =>
            i === 1
              ? {
                  ...item,
                  facilities: plants.map((p) => ({ label: p.plantNm, checked: defaultSelected })),
                }
              : item,
          ),
        }
      }),
    )
    setAllSolarPlantsVisible(defaultSelected, seqs)
  }, [plants, setAllSolarPlantsVisible, defaultSelected])

  // API에서 PET 수거기 목록이 로드되면 G4 시설 목록 업데이트 (초기엔 숨김)
  useEffect(() => {
    setCategories((prev) =>
      prev.map((c) => {
        if (c.id !== 'G4') return c
        return {
          ...c,
          items: c.items.map((item, i) =>
            i === 0
              ? {
                  ...item,
                  facilities: petCollectors.map((p) => ({ label: p.name, checked: false })),
                }
              : item,
          ),
        }
      }),
    )
    setAllPetCollectorsVisible(false)
  }, [petCollectors, setAllPetCollectorsVisible])

  // 수거로봇 목록 로드 (초기엔 숨김)
  //
  // 로봇은 15초마다 다시 받는다. 받을 때마다 목록을 새로 만들면 사용자가 켜 둔
  // 체크가 15초마다 풀린다. 그래서 '어떤 로봇이 있는지'가 바뀔 때만 다시 만들고,
  // 위치만 바뀐 응답은 목록을 건드리지 않는다.
  const robotKey = robots
    .map((r) => r.id)
    .sort()
    .join(',')
  useEffect(() => {
    setCategories((prev) =>
      prev.map((c) => {
        if (c.id !== 'G4') return c
        return {
          ...c,
          items: c.items.map((item, i) =>
            i === 1
              ? {
                  ...item,
                  facilities: robots.map((r) => ({ label: r.name, checked: false })),
                }
              : item,
          ),
        }
      }),
    )
    setAllRobotsVisible(false)
    // robots 는 15초마다 새 배열로 온다. 구성이 바뀔 때만 돌아야 하므로 robotKey 로만 건다.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [robotKey, setAllRobotsVisible])

  // G3 탄소포집기 목록 로드
  useEffect(() => {
    setCategories((prev) =>
      prev.map((c) => {
        if (c.id !== 'G3') return c
        return {
          ...c,
          items: c.items.map((item, i) =>
            i === 0
              ? {
                  ...item,
                  facilities: carbonCollectors.map((d) => ({ label: d.name, checked: false })),
                }
              : item,
          ),
        }
      }),
    )
    setAllCarbonCollectorsVisible(false)
  }, [carbonCollectors, setAllCarbonCollectorsVisible])

  // G3 토양IoT 목록 로드
  useEffect(() => {
    setCategories((prev) =>
      prev.map((c) => {
        if (c.id !== 'G3') return c
        return {
          ...c,
          items: c.items.map((item, i) =>
            i === 1
              ? {
                  ...item,
                  facilities: soilIoTs.map((d) => ({ label: d.name, checked: false })),
                }
              : item,
          ),
        }
      }),
    )
    setAllSoilIoTsVisible(false)
  }, [soilIoTs, setAllSoilIoTsVisible])

  const toggleCheck = (id: string) => {
    const cat = categories.find((c) => c.id === id)
    if (!cat) return
    const newChecked = !cat.checked
    if (id === 'G1') {
      setAllGreenBuildingsVisible(
        newChecked,
        buildings.map((b) => b.complexCode),
      )
      setAllSolarPlantsVisible(
        newChecked,
        plants.map((p) => p.plantSeq.toString()),
      )
    }
    if (id === 'G3') {
      setAllCarbonCollectorsVisible(
        newChecked,
        carbonCollectors.map((d) => d.id),
      )
      setAllSoilIoTsVisible(
        newChecked,
        soilIoTs.map((d) => d.id),
      )
    }
    if (id === 'G4') {
      setAllPetCollectorsVisible(
        newChecked,
        petCollectors.map((p) => p.id),
      )
      setAllRobotsVisible(
        newChecked,
        robots.map((r) => r.id),
      )
    }
    setCategories((prev) =>
      prev.map((c) => {
        if (c.id !== id) return c
        return {
          ...c,
          checked: newChecked,
          items: c.items.map((item) => ({
            ...item,
            checked: newChecked,
            facilities: item.facilities.map((f) => ({ ...f, checked: newChecked })),
          })),
        }
      }),
    )
  }

  const toggleExpand = (id: string) => {
    setCategories((prev) => prev.map((c) => (c.id === id ? { ...c, expanded: !c.expanded } : c)))
  }

  const toggleSubGroup = (catId: string, itemIndex: number) => {
    if (catId === 'G1') {
      const item = categories.find((c) => c.id === 'G1')?.items[itemIndex]
      if (item) {
        const allChecked = item.facilities.every((f) => f.checked)
        if (itemIndex === 0) {
          item.facilities.forEach((_, fi) => {
            if (buildings[fi]) setGreenBuildingVisible(buildings[fi].complexCode, !allChecked)
          })
        } else if (itemIndex === 1) {
          item.facilities.forEach((_, fi) => {
            if (plants[fi]) setSolarPlantVisible(plants[fi].plantSeq.toString(), !allChecked)
          })
        }
      }
    }
    if (catId === 'G3') {
      const item = categories.find((c) => c.id === 'G3')?.items[itemIndex]
      if (item) {
        const allChecked = item.facilities.every((f) => f.checked)
        if (itemIndex === 0) {
          item.facilities.forEach((_, fi) => {
            if (carbonCollectors[fi])
              setCarbonCollectorVisible(carbonCollectors[fi].id, !allChecked)
          })
        } else if (itemIndex === 1) {
          item.facilities.forEach((_, fi) => {
            if (soilIoTs[fi]) setSoilIoTVisible(soilIoTs[fi].id, !allChecked)
          })
        }
      }
    }
    if (catId === 'G4') {
      const item = categories.find((c) => c.id === 'G4')?.items[itemIndex]
      if (item) {
        const allChecked = item.facilities.every((f) => f.checked)
        if (itemIndex === 0) {
          item.facilities.forEach((_, fi) => {
            if (petCollectors[fi]) setPetCollectorVisible(petCollectors[fi].id, !allChecked)
          })
        } else if (itemIndex === 1) {
          item.facilities.forEach((_, fi) => {
            if (robots[fi]) setRobotVisible(robots[fi].id, !allChecked)
          })
        }
      }
    }
    setCategories((prev) =>
      prev.map((c) => {
        if (c.id !== catId) return c
        const item = c.items[itemIndex]
        let newItems: CategoryItem[]
        if (item.facilities.length === 0) {
          newItems = c.items.map((it, i) =>
            i === itemIndex ? { ...it, checked: !it.checked } : it,
          )
        } else {
          const allChecked = item.facilities.every((f) => f.checked)
          newItems = c.items.map((it, i) => {
            if (i !== itemIndex) return it
            return { ...it, facilities: it.facilities.map((f) => ({ ...f, checked: !allChecked })) }
          })
        }
        const parentChecked = newItems.every((it) =>
          it.facilities.length === 0
            ? (it.checked ?? false)
            : it.facilities.every((f) => f.checked),
        )
        return { ...c, checked: parentChecked, items: newItems }
      }),
    )
  }

  // G3 장비는 IoT 플랫폼이 좌표를 주지 않는 경우가 있어 null 을 받는다.
  const flyToFacility = (lon: number | null, lat: number | null) => {
    const { map } = useMapStore.getState()
    if (!map || map.isDestroyed() || lon == null || lat == null) return
    if (!Number.isFinite(lon) || !Number.isFinite(lat)) return
    if (Math.abs(lon) > 180 || Math.abs(lat) > 90 || (lon === 0 && lat === 0)) return
    map.camera.cancelFlight()
    map.camera.flyToBoundingSphere(new BoundingSphere(Cartesian3.fromDegrees(lon, lat), 0), {
      duration: 0,
      offset: new HeadingPitchRange(map.camera.heading, map.camera.pitch, 2000),
    })
  }

  const toggleFacility = (catId: string, itemIndex: number, facilityIndex: number) => {
    if (catId === 'G1') {
      const facility = categories.find((c) => c.id === 'G1')?.items[itemIndex]?.facilities[
        facilityIndex
      ]
      if (facility) {
        if (itemIndex === 0 && buildings[facilityIndex]) {
          setGreenBuildingVisible(buildings[facilityIndex].complexCode, !facility.checked)
          if (!facility.checked)
            flyToFacility(buildings[facilityIndex].lon, buildings[facilityIndex].lat)
        } else if (itemIndex === 1 && plants[facilityIndex]) {
          setSolarPlantVisible(plants[facilityIndex].plantSeq.toString(), !facility.checked)
          if (!facility.checked)
            flyToFacility(plants[facilityIndex].longitude, plants[facilityIndex].latitude)
        }
      }
    }
    if (catId === 'G3') {
      const facility = categories.find((c) => c.id === 'G3')?.items[itemIndex]?.facilities[
        facilityIndex
      ]
      if (facility) {
        if (itemIndex === 0 && carbonCollectors[facilityIndex]) {
          setCarbonCollectorVisible(carbonCollectors[facilityIndex].id, !facility.checked)
          if (!facility.checked)
            flyToFacility(carbonCollectors[facilityIndex].lon, carbonCollectors[facilityIndex].lat)
        } else if (itemIndex === 1 && soilIoTs[facilityIndex]) {
          setSoilIoTVisible(soilIoTs[facilityIndex].id, !facility.checked)
          if (!facility.checked)
            flyToFacility(soilIoTs[facilityIndex].lon, soilIoTs[facilityIndex].lat)
        }
      }
    }
    if (catId === 'G4') {
      const facility = categories.find((c) => c.id === 'G4')?.items[itemIndex]?.facilities[
        facilityIndex
      ]
      if (facility) {
        if (itemIndex === 0 && petCollectors[facilityIndex]) {
          setPetCollectorVisible(petCollectors[facilityIndex].id, !facility.checked)
          if (!facility.checked)
            flyToFacility(petCollectors[facilityIndex].lon, petCollectors[facilityIndex].lat)
        } else if (itemIndex === 1 && robots[facilityIndex]) {
          setRobotVisible(robots[facilityIndex].id, !facility.checked)
          // 위치를 받지 못한 로봇은 flyToFacility 가 null 을 걸러낸다.
          if (!facility.checked) flyToFacility(robots[facilityIndex].lon, robots[facilityIndex].lat)
        }
      }
    }
    setCategories((prev) =>
      prev.map((c) => {
        if (c.id !== catId) return c
        const newItems = c.items.map((item, i) => {
          if (i !== itemIndex) return item
          return {
            ...item,
            facilities: item.facilities.map((f, fi) =>
              fi === facilityIndex ? { ...f, checked: !f.checked } : f,
            ),
          }
        })
        const parentChecked = newItems.every((it) =>
          it.facilities.length === 0
            ? (it.checked ?? false)
            : it.facilities.every((f) => f.checked),
        )
        return { ...c, checked: parentChecked, items: newItems }
      }),
    )
  }

  return (
    <>
      {categories.map((cat) => (
        <FacilityItem
          key={cat.id}
          id={cat.id}
          label={cat.label}
          icon={cat.icon}
          iconBgColor={cat.iconBgColor}
          checked={cat.checked}
          expanded={cat.expanded}
          items={cat.items}
          description={cat.description}
          onToggleCheck={() => toggleCheck(cat.id)}
          onToggleExpand={() => toggleExpand(cat.id)}
          onSubGroupChange={(itemIndex) => toggleSubGroup(cat.id, itemIndex)}
          onFacilityChange={(itemIndex, facilityIndex) =>
            toggleFacility(cat.id, itemIndex, facilityIndex)
          }
        />
      ))}
    </>
  )
}

export default FacilitySelectBox