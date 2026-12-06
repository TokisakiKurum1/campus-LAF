package com.campusmarket.service;

import com.campusmarket.ai.AiClient;
import com.campusmarket.entity.Category;
import com.campusmarket.entity.Item;
import com.campusmarket.entity.Location;
import com.campusmarket.repository.AiMatchRepository;
import com.campusmarket.repository.CategoryRepository;
import com.campusmarket.repository.ItemRepository;
import com.campusmarket.repository.LocationRepository;
import com.campusmarket.service.impl.AiMatchServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 撮合规则单测：用假的模型客户端固定返回 JSON，验证"阈值、落库、通知"三件事。
 *
 * <p>这里不碰数据库也不碰网络，跑得很快；真实链路（含降级）由 AiIntegrationTest 覆盖。</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AiMatchServiceTest {

    @Mock
    private ItemRepository itemRepository;
    @Mock
    private AiMatchRepository aiMatchRepository;
    @Mock
    private MessageService messageService;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private LocationRepository locationRepository;

    private Item lostItem;
    private Item foundItem;

    @BeforeEach
    void setUp() {
        lostItem = item(1L, 10L, "LOST", "丢失蓝色雨伞", "图书馆一楼，伞柄有贴纸");
        foundItem = item(2L, 20L, "FOUND", "捡到一把雨伞", "图书馆捡到，深蓝色，伞柄有贴纸");

        when(itemRepository.findById(1L)).thenReturn(Optional.of(lostItem));
        when(itemRepository.findMatchCandidates(eq(1L), eq("LOST"), anyLong(), anyLong(), any(), any()))
                .thenReturn(List.of(foundItem));
        when(categoryRepository.findAll()).thenReturn(List.of(category(5L, "生活用品")));
        when(locationRepository.findAll()).thenReturn(List.of(location(6L, "图书馆一楼")));
        when(aiMatchRepository.existsByItemIdAndMatchedItemId(1L, 2L)).thenReturn(false);
    }

    @Test
    @DisplayName("分数达到阈值：落库并给双方各发一条站内消息")
    void savesAndNotifiesWhenScoreAboveThreshold() {
        AiMatchServiceImpl service = service("""
                {"matches":[{"id":2,"score":88,"reason":"同为蓝色雨伞且地点一致"}]}
                """);

        service.matchPublished(1L);

        ArgumentCaptor<com.campusmarket.entity.AiMatch> captor =
                ArgumentCaptor.forClass(com.campusmarket.entity.AiMatch.class);
        verify(aiMatchRepository).save(captor.capture());
        assertThat(captor.getValue().getItemId()).isEqualTo(1L);
        assertThat(captor.getValue().getMatchedItemId()).isEqualTo(2L);
        assertThat(captor.getValue().getScore()).isEqualTo(88);

        verify(messageService, org.mockito.Mockito.times(2))
                .notify(anyLong(), eq("SYSTEM"), anyString(), anyString(), eq("ITEM"), anyLong());
    }

    @Test
    @DisplayName("分数低于阈值：不落库、不打扰用户")
    void ignoresLowScore() {
        AiMatchServiceImpl service = service("""
                {"matches":[{"id":2,"score":30,"reason":"只是同类物品"}]}
                """);

        service.matchPublished(1L);

        verify(aiMatchRepository, never()).save(any());
        verifyNoInteractions(messageService);
    }

    @Test
    @DisplayName("同一对信息已存在：不重复落库、不重复通知")
    void skipsDuplicatePair() {
        when(aiMatchRepository.existsByItemIdAndMatchedItemId(1L, 2L)).thenReturn(true);
        AiMatchServiceImpl service = service("""
                {"matches":[{"id":2,"score":90,"reason":"高度相似"}]}
                """);

        service.matchPublished(1L);

        verify(aiMatchRepository, never()).save(any());
        verifyNoInteractions(messageService);
    }

    @Test
    @DisplayName("AI 未启用：直接返回，不查库")
    void doesNothingWhenAiDisabled() {
        AiClient disabledClient = new AiClient(false, "", "http://localhost:1", "deepseek-chat", 200, 3,
                JsonMapper.builder().build());
        AiMatchServiceImpl service = new AiMatchServiceImpl(itemRepository, aiMatchRepository, messageService,
                disabledClient, categoryRepository, locationRepository);

        service.matchPublished(1L);

        verifyNoInteractions(itemRepository);
        verifyNoInteractions(aiMatchRepository);
    }

    private AiMatchServiceImpl service(String json) {
        return new AiMatchServiceImpl(itemRepository, aiMatchRepository, messageService,
                new FakeAiClient(json), categoryRepository, locationRepository);
    }

    private static Item item(Long id, Long publisherId, String type, String title, String description) {
        Item item = new Item();
        item.setId(id);
        item.setPublisherId(publisherId);
        item.setType(type);
        item.setCategoryId(5L);
        item.setLocationId(6L);
        item.setTitle(title);
        item.setDescription(description);
        item.setEventTime(LocalDateTime.now().minusDays(1));
        item.setContactName("测试");
        item.setContactPhone("13800000000");
        item.setStatus("PUBLISHED");
        return item;
    }

    private static Category category(Long id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setCode("DAILY");
        category.setName(name);
        return category;
    }

    private static Location location(Long id, String name) {
        Location location = new Location();
        location.setId(id);
        location.setCode("LIBRARY_1F");
        location.setName(name);
        return location;
    }

    /** 固定返回给定 JSON 的模型客户端，不发起任何网络请求。 */
    private static final class FakeAiClient extends AiClient {

        private final String json;

        private FakeAiClient(String json) {
            super(true, "test-key", "http://localhost:1", "deepseek-chat", 200, 3, JsonMapper.builder().build());
            this.json = json;
        }

        @Override
        public boolean available() {
            return true;
        }

        @Override
        public Optional<String> chatJson(String systemPrompt, String userPrompt) {
            return Optional.of(json);
        }
    }
}
