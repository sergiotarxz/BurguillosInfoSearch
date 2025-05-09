package info.burguillos.search;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.FileSystems;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.util.FileSystemUtils;

import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.document.TextField;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.Document;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.NIOFSDirectory;
import org.apache.lucene.store.NativeFSLockFactory;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.queryparser.classic.MultiFieldQueryParser;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.queryparser.classic.ParseException;

class ResponseBool {
    private boolean ok;
    private String reason;
    public String getreason() {
        return reason;
    }
    public void setReason(String reason) {
        this.reason = reason;
    }
    public boolean getOk() {
        return ok;
    }
    public void setOk(boolean ok) {
        this.ok = ok;
    }
}

class SearchObject {
    private String title;
    @JsonProperty(required = false)
    private String lang;
    private String titleNormalized;
    private String author;
    private String authorNormalized;
    private String content;
    private String contentNormalized;
    private String url;
    private String urlNormalized;
    private String urlImage;
    private String urlImageNormalized;
    private String vendor;
    public String getLang() {
        return lang;
    }
    public String getTitle() {
        return title;
    }
    public String getTitleNormalized() {
        return titleNormalized;
    }
    public void setLang(String lang) {
        this.lang = lang;
    }
    public void setTitle(String title) {
        this.title = title;
    }
    public void setTitleNormalized(String titleNormalized) {
        this.titleNormalized = titleNormalized;
    }
    public String getAuthor() {
        return author;
    }
    public String getAuthorNormalized() {
        return authorNormalized;
    }
    public void setAuthor(String author) {
        this.author = author;
    }
    public void setAuthorNormalized(String authorNormalized) {
        this.authorNormalized = authorNormalized;
    }
    public String getContent() {
        return content;
    }
    public void setContent(String content) {
        this.content = content;
    }
    public String getContentNormalized() {
        return contentNormalized;
    }
    public void setContentNormalized(String contentNormalized) {
        this.contentNormalized = contentNormalized;
    }
    public String getUrl() {
        return url;
    }
    public void setUrl(String url) {
        this.url = url;
    }
    public String getUrlNormalized() {
        return urlNormalized;
    }
    public void setUrlNormalized(String urlNormalized) {
        this.urlNormalized = urlNormalized;
    }
    public String getUrlImage() {
        return urlImage;
    }
    public void setUrlImage(String urlImage) {
        this.urlImage = urlImage;
    }
    public String getUrlImageNormalized() {
        return urlImageNormalized;
    }
    public void setUrlImageNormalized(String urlImageNormalized) {
        this.urlImageNormalized = urlImageNormalized;
    }
    public String getVendor() {
        return vendor;
    }
    public void setVendor(String vendor) {
        this.vendor = vendor;
    }
}

class ResponseSearch extends ResponseBool {
    private List<SearchObject> searchObjects;
    public List<SearchObject> getSearchObjects() {
        return searchObjects;
    }
    public void setSearchObjects(List<SearchObject> searchObjects) {
        this.searchObjects = searchObjects;
    }
}

@RestController
class LoadContentController {
    @GetMapping("/")
    public ResponseBool root() {
        ResponseBool response = new ResponseBool();
        response.setOk(true);
        return response;
    }

    private ResponseBool returnFail(String reason) {
        ResponseBool response = new ResponseBool();
        response.setOk(false);
        response.setReason(reason);
        return response;
    }

    @GetMapping(value="/search/{indexName}")
    public ResponseBool search(@PathVariable String indexName,
                               @RequestParam(name = "q") String searchQuery) {
        if (indexName == null) {
            return returnFail("No queryString.");
        }
        if (indexName.contains("..") || indexName.contains("/")) {
            return returnFail("Invalid indexName.");
        }
        Path pathIndex = FileSystems.getDefault().getPath("indexes", indexName);
        StandardAnalyzer analyzer = new StandardAnalyzer();
        if (!Files.exists(pathIndex, LinkOption.NOFOLLOW_LINKS)) {
            return returnFail("No such index.");
        }
        try {
            Directory index = new NIOFSDirectory(pathIndex, NativeFSLockFactory.INSTANCE);
            Query q = new MultiFieldQueryParser(new String[] {"titleNormalized", "contentNormalized", "vendor"}, analyzer).parse(searchQuery);
            IndexReader reader = DirectoryReader.open(index);
            IndexSearcher searcher = new IndexSearcher(reader);
            TopDocs docs = searcher.search(q, 10);
            ScoreDoc[] hits = docs.scoreDocs;
            List<SearchObject> searchObjects = new ArrayList<SearchObject>();
            for (int i = 0; i < hits.length; ++i) {
                int docId = hits[i].doc;
                Document d = searcher.doc(docId);
                SearchObject searchObject = readDocument(d);
                searchObjects.add(searchObject);
            }
            ResponseSearch responseSearch = new ResponseSearch();
            responseSearch.setSearchObjects(searchObjects);
            responseSearch.setOk(true);
            return responseSearch;
        } catch (IOException e) {
            e.printStackTrace();
            return returnFail("Failed to read index.");
        } catch (ParseException e) {
            e.printStackTrace();
            return returnFail("Unable to understand query.");
        }
    }

    public static SearchObject readDocument(Document d) {
        SearchObject searchObject = new SearchObject();
        searchObject.setTitle(d.get("title"));
        searchObject.setLang(d.get("lang"));
        String author = d.get("author");
        if (author != null) {
            searchObject.setAuthor(author);
        }
        String content = d.get("content");
        if (content.length() > 120) {
            content = content.substring(0, 120);
        }
        searchObject.setContent(content);
        searchObject.setUrl(d.get("url"));
        String urlImage = d.get("urlImage");
        if (urlImage != null) {
            searchObject.setUrlImage(urlImage);
        }
        String vendor = d.get("vendor");
        if (vendor != null) {
            searchObject.setVendor(vendor);
        }
        return searchObject;
    }

    @PutMapping(value="/index/{indexName}")
    public ResponseBool create_index(@PathVariable String indexName, @RequestBody List<SearchObject> searchObjects) {
        try {
            if (indexName == null) {
                return returnFail("No indexName passed.");
            }
            if (indexName.contains("..") || indexName.contains("/")) {
                return returnFail("Invalid indexName.");
            }
            Path pathIndex = FileSystems.getDefault().getPath("indexes", indexName);
            StandardAnalyzer analyzer = new StandardAnalyzer();
            if (Files.exists(pathIndex, LinkOption.NOFOLLOW_LINKS)) {
                FileSystemUtils.deleteRecursively(pathIndex);
            }
            Files.createDirectories(pathIndex);
            Directory index = new NIOFSDirectory(pathIndex, NativeFSLockFactory.INSTANCE);

            IndexWriterConfig config = new IndexWriterConfig(analyzer);

            IndexWriter w = new IndexWriter(index, config);
            for (SearchObject searchObject : searchObjects) {
                addDoc(w, searchObject);
            }
            w.close();
            ResponseBool response = new ResponseBool();
            response.setOk(true);
            return response;
        } catch (Exception e) {
            e.printStackTrace();
            return returnFail("I/O Error.");
        }
    }

    public static void addDoc(IndexWriter w, SearchObject searchObject) throws IOException {
        Document doc = new Document();
        doc.add(new TextField("title", searchObject.getTitle(), Field.Store.YES));
        if (searchObject.getLang() != null) {
            doc.add(new TextField("lang", searchObject.getLang(), Field.Store.YES));
        }
        doc.add(new TextField("titleNormalized", searchObject.getTitleNormalized(), Field.Store.YES));
        if (searchObject.getAuthor() != null) {
            doc.add(new TextField("author", searchObject.getAuthor(), Field.Store.YES));
        }
        doc.add(new TextField("content", searchObject.getContent(), Field.Store.YES));
        doc.add(new TextField("contentNormalized", searchObject.getContentNormalized(), Field.Store.YES));
        doc.add(new TextField("url", searchObject.getUrl(), Field.Store.YES));
        if (searchObject.getUrlImage() != null) {
            doc.add(new TextField("urlImage", searchObject.getUrlImage(), Field.Store.YES));
        }
        if (searchObject.getVendor() != null) {
            doc.add(new TextField("vendor", searchObject.getVendor(), Field.Store.YES));
        }
        w.addDocument(doc);
    }
}
