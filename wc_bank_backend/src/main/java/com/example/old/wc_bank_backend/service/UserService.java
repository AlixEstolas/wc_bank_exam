package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.User;
import com.example.old.wc_bank_backend.repository.UserRepository;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class UserService {

    private static final List<String> NAMES = List.of(
            // Nordic
            "Astrid Lindqvist",
            "Bjorn Halvorsen",
            "Ingrid Solberg",
            "Lars Bergstrom",
            "Freja Nyholm",
            "Oskar Eklund",
            "Sigrid Dahl",
            "Henrik Moller",
            "Maja Lindholm",
            "Erik Sorensen",
            "Elin Vestergaard",
            "Nils Aaberg",
            "Frej Andersen",
            "Kari Nystrom",
            "Jorgen Bakken",
            "Sanna Koskinen",
            "Tuomas Virtanen",
            "Aino Makinen",
            "Mikael Korhonen",
            "Linnea Jarvinen",
            "Olav Strand",
            "Ragnhild Fjellheim",
            "Stefan Holm",
            "Karin Blomqvist",
            "Emilie Fossum",
            "Anders Krogh",
            "Birgitta Sandvik",
            "Halvor Mikkelsen",
            "Soren Lindgren",
            "Torbjorn Aas",
            "Annika Sjoberg",
            "Gustav Wallin",
            "Marit Odegard",
            "Vidar Skoglund",
            "Ebba Lofgren",
            "Magnus Ahlstrom",
            "Runa Hjartardottir",
            "Leif Thorvaldsen",
            "Saga Bengtsson",
            "Jonas Norberg",
            "Helga Bjarnadottir",
            "Kasper Nygaard",
            "Ida Stenback",
            "Pekka Laine",
            "Saara Heikkinen",
            "Arvid Nystedt",
            "Matilda Rask",
            "Trygve Hauge",
            "Wilma Forsberg",
            "Stellan Kjaer",
            "Greta Sjostrom",
            "Olli Salminen",
            "Signe Hovland",
            "Viktor Lunde",
            "Ingvar Berglund",
            "Elsa Nikula",
            "Aksel Tonder",
            "Liv Solheim",
            "Rasmus Vinter",
            "Asta Ekstrom",
            // Chinese
            "Wei Chen",
            "Mei Lin",
            "Jian Wang",
            "Xiaoyu Li",
            "Hao Zhang",
            "Yan Liu",
            "Ming Zhao",
            "Ling Huang",
            "Tao Zhou",
            "Fang Wu",
            "Jing Xu",
            "Peng Sun",
            "Hui Ma",
            "Lei Zhu",
            "Na Hu",
            "Bo Guo",
            "Ting He",
            "Kai Gao",
            "Ying Luo",
            "Chao Zheng",
            "Xue Liang",
            "Zhen Xie",
            "Xin Song",
            "Yu Tang",
            "Ping Deng",
            "Gang Cao",
            "Lan Feng",
            "Qiang Peng",
            "Yi Xiao",
            "Rui Tian",
            "Dan Dong",
            "Sheng Pan",
            "Ai Yuan",
            "Yong Fan",
            "Min Jiang",
            "Jun Fu",
            "Shuang Shen",
            "Zhe Zhong",
            "Wan Lu",
            "Chun Dai",
            "Hai Cui",
            "Lian Ye",
            "Ning Cheng",
            "Jia Su",
            "Biyu Han",
            "Xiang Ren",
            "Kexin Yao",
            "Zhihao Meng",
            "Yuxi Long",
            "Siyuan Wan",
            "Qing Duan",
            "Zihan Lei",
            "Ruoxi Qian",
            "Yichen Jin",
            "Wenqing Cai",
            "Jiahao Gu",
            "Meiling Zhan",
            "Ziyang Qiu",
            "Yutong Shi",
            "Cheng Bao"
    );

    @Resource
    UserRepository userRepository;

    RestClient client = RestClient.create("http://localhost:8067");

    public User createUser() {
        List<String> newCards = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            newCards.add(
                    client.post().uri("cms/card/createTestCard").retrieve().body(String.class)
            );
        }

        return userRepository.save(
                User.builder()
                        .userId(UUID.randomUUID().toString().substring(0, 6))
                        .username(randomName())
                        .ownedCards(newCards)
                        .build()
        );
    }

    private String randomName() {
        return NAMES.get(ThreadLocalRandom.current().nextInt(NAMES.size()));
    }
}
