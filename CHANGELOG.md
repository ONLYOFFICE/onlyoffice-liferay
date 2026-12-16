# Change Log

##
## Added
- support Liferay DXP 2026.*

## Changed
- dropped support for Liferay Portal CE 7.2, CE 7.3 and Liferay DXP 7.2
- updated com.onlyoffice:docs-integration-sdk to v1.11.0, see [ONLYOFFICE/docs-integration-sdk-java v1.11.0](https://github.com/ONLYOFFICE/docs-integration-sdk-java/releases/tag/v1.11.0)
- tokens of the download and callback requests are refused when issued for another operation

## Fixed
- a document stayed locked when ONLYOFFICE Docs closed the editing session without naming a user
- force save by timer or by command was not saved
- versions are saved on behalf of the author of the changes, not of the user who closed the editor last
- co-editors opening a document at the same time could get an error, as their connections fought over the document lock
- on Liferay DXP 2026.Q1 and later a co-editor joining an open document got an error, and the document lock could expire before the editing session ended
- changes were not saved when saving them after the editing session failed on a temporary server error, such as a database transaction conflict: ONLYOFFICE Docs now retries such a save
- the "Server address for internal requests from ONLYOFFICE Docs" setting was ignored since 3.0.0: ONLYOFFICE Docs always got the external address of the portal. Check the value of this setting before updating, as it takes effect again

## 3.1.0
## Added
- support ONLYOFFICE Docs v9.1.0

## Changed
- updated version of com.onlyoffice:docs-integration-sdk
    - extended supported formats
    - added type documents DIAGRAM
    - extended empty file templates

## 3.0.0
## Added
- editing pdf
- shardkey parameter
- drop users from editor on unlock document
- preview for all types supported for viewing

## Changed
- migrate to maven build
- create pdf instead docxf
- delete create oform from docxf
- core of the plugin has been moved to com.onlyoffice.docs-integration-sdk (https://github.com/ONLYOFFICE/docs-integration-sdk-java)
- address of the convert service, /converter instead /ConvertService.ashx
- default token lifetime is 5 minutes
- default empty file templates

## 2.4.0
## Added
- compatible with Liferay CE 7.4 GA44 - GA73
- compatible with Liferay DXP 7.4 U44 - U73

## 2.3.0
## Added
- Chinese (Traditional, Taiwan), Basque (Spain) and Malay (Malaysia) empty file templates
- new route to open in desktop app
- setting jwt header on configuration page


## 2.2.0
## Added
- preview of the documents
- keep intermediate versions when editing (forcesave)
- Galician empty file templates

## Changed
- checkin/checkout instead of lock/unlock
- fixed deployment error for portal-7.4 [#24](https://github.com/ONLYOFFICE/onlyoffice-liferay/issues/24)

## 2.1.0
## Added
- support docxf and oform formats
- create blank docxf from creation menu
- create oform from docxf from document manager
- "save as" in editor

## 2.0.0
## Added
- Ability to create documents
- Desktop mode
- goback from editor
- DE, ES, FR, IT, PT_BR, RU translations

## Changed
- apache license

## 1.1.0
## Fixed
- Fixed an issue with collaborative editing
- Fixed an issue when only admin user could trigger convertation
- Fixed an issue with user permissions

## 1.0.0
## Added
- Edit option for DOCX, XLSX, PPTX.
- View and convert options for ODT, ODS, ODP, DOC, XLS, PPT.
- Configuration page
- JWT support
